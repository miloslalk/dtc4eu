package eu.dtc4eu.website;

import eu.dtc4eu.website.publicapi.PublishedContent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Security review, 30 Nov 2026: galleries and media are public only while
 * published content uses them, so a draft's files can't be found by counting ids.
 * The tests run without object storage, so they check the publication rule and
 * the 404 that precedes any storage access.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class PublishedMediaIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16");

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PublishedContent publishedContent;

    private long media(String name) {
        return jdbc.queryForObject("insert into media_assets (filename, content_type, size_bytes, storage_key)"
                + " values (?, 'image/png', 1, ?) returning id", Long.class, name, UUID.randomUUID().toString());
    }

    private long page(String slug, String status) {
        return jdbc.queryForObject("insert into pages (slug, title, status) values (?, ?, ?) returning id",
                Long.class, slug, slug, status);
    }

    private void block(long pageId, int order, String type, String payload) {
        jdbc.update("insert into page_blocks (page_id, sort_order, block_type, payload) values (?, ?, ?, ?::jsonb)",
                pageId, order, type, payload);
    }

    private long gallery(String slug) {
        return jdbc.queryForObject("insert into galleries (slug, name) values (?, ?) returning id",
                Long.class, slug, slug);
    }

    @Test
    void blockFieldsOfPublishedPagesMakeMediaPublic() {
        long hero = media("hero.png");
        long logo = media("logo.png");
        long download = media("download.pdf");
        long draftOnly = media("draft.png");
        long published = page("pm-published", "PUBLISHED");
        block(published, 1, "HERO", "{\"heading\": \"H\", \"imageMediaId\": " + hero + "}");
        block(published, 2, "PARTNERS", "{\"items\": [{\"name\": \"P\", \"logoMediaId\": " + logo + "}]}");
        block(published, 3, "DOWNLOADS", "{\"items\": [{\"title\": \"D\", \"mediaId\": \"" + download + "\"}]}");
        block(page("pm-draft", "DRAFT"), 1, "HERO", "{\"heading\": \"H\", \"imageMediaId\": " + draftOnly + "}");

        assertThat(publishedContent.mediaIsPublic(hero)).isTrue();
        assertThat(publishedContent.mediaIsPublic(logo)).isTrue();
        assertThat(publishedContent.mediaIsPublic(download)).isTrue();
        assertThat(publishedContent.mediaIsPublic(draftOnly)).isFalse();
        assertThat(rest.getForEntity("/api/public/media/" + draftOnly, String.class).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void newsCoversAndLinksCountOnlyOncePublished() {
        long cover = media("cover.png");
        long linked = media("linked.pdf");
        long prefix = media("prefix.png");
        jdbc.update("insert into news_posts (slug, title, body_html, cover_media_id, status) values"
                + " ('pm-news', 'N', ?, ?, 'DRAFT')", "<a href=\"/api/public/media/" + linked + "\">file</a>", cover);
        assertThat(publishedContent.mediaIsPublic(cover)).isFalse();
        assertThat(publishedContent.mediaIsPublic(linked)).isFalse();

        jdbc.update("update news_posts set status = 'PUBLISHED', published_at = now() where slug = 'pm-news'");
        assertThat(publishedContent.mediaIsPublic(cover)).isTrue();
        assertThat(publishedContent.mediaIsPublic(linked)).isTrue();
        // a link to media 12 does not publish media 1
        jdbc.update("insert into news_posts (slug, title, body_html, status) values ('pm-news-2', 'N', ?, 'PUBLISHED')",
                "<a href=\"/api/public/media/" + prefix + "0\">other</a>");
        assertThat(publishedContent.mediaIsPublic(prefix)).isFalse();
    }

    @Test
    void galleriesAndTheirImagesArePublicOnlyOnAPublishedPage() {
        long image = media("gallery.png");
        long galleryId = gallery("pm-gallery");
        jdbc.update("insert into gallery_images (gallery_id, media_id) values (?, ?)", galleryId, image);

        assertThat(publishedContent.galleryIsPublic(galleryId)).isFalse();
        assertThat(publishedContent.mediaIsPublic(image)).isFalse();
        assertThat(rest.getForEntity("/api/public/galleries/pm-gallery", String.class).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(rest.getForEntity("/api/public/galleries/id/" + galleryId, String.class).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        block(page("pm-gallery-page", "PUBLISHED"), 1, "GALLERY", "{\"galleryId\": " + galleryId + "}");
        assertThat(publishedContent.galleryIsPublic(galleryId)).isTrue();
        assertThat(publishedContent.mediaIsPublic(image)).isTrue();
        assertThat(rest.getForEntity("/api/public/galleries/pm-gallery", String.class).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    void theCmsContentEndpointRequiresSignIn() {
        assertThat(rest.getForEntity("/api/admin/media/" + media("admin.png") + "/content", String.class)
                .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
