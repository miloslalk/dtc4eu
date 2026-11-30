package eu.dtc4eu.website.publicapi;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Galleries and media are public only while published content uses them
 * (security review, 30 Nov 2026): ids are sequential, so a file uploaded for a
 * draft must not be reachable by counting through them. The references are the
 * block fields of {@code BlockRegistry} (HERO / IMAGE_TEXT {@code imageMediaId},
 * PARTNERS {@code logoMediaId}, DOWNLOADS {@code mediaId}, GALLERY
 * {@code galleryId}), news covers, images of a public gallery, and hand-made
 * links to {@code /api/public/media/{id}} in published HTML.
 */
@Component
@RequiredArgsConstructor
public class PublishedContent {

    private static final String PUBLISHED_GALLERY_BLOCK = "select 1 from page_blocks b"
            + " join pages p on p.id = b.page_id"
            + " where p.status = 'PUBLISHED' and b.block_type = 'GALLERY'"
            + " and b.payload ->> 'galleryId' = %s";

    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public boolean galleryIsPublic(long galleryId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("select exists ("
                + PUBLISHED_GALLERY_BLOCK.formatted("cast(? as text)") + ")", Boolean.class, galleryId));
    }

    @Transactional(readOnly = true)
    public boolean mediaIsPublic(long mediaId) {
        String link = "/api/public/media/" + mediaId + "([^0-9]|$)";
        return Boolean.TRUE.equals(jdbc.queryForObject("select"
                        + " exists (select 1 from news_posts n where n.status = 'PUBLISHED'"
                        + "   and (n.cover_media_id = ? or n.body_html ~ ?))"
                        + " or exists (select 1 from page_blocks b join pages p on p.id = b.page_id"
                        + "   where p.status = 'PUBLISHED' and (jsonb_path_exists(b.payload,"
                        + "     '$.** ? (@.imageMediaId == $id || @.logoMediaId == $id || @.mediaId == $id"
                        + "       || @.imageMediaId == $sid || @.logoMediaId == $sid || @.mediaId == $sid)',"
                        + "     jsonb_build_object('id', cast(? as bigint), 'sid', cast(? as text)))"
                        + "     or b.payload::text ~ ?))"
                        + " or exists (select 1 from gallery_images gi where gi.media_id = ?"
                        + "   and exists (" + PUBLISHED_GALLERY_BLOCK.formatted("cast(gi.gallery_id as text)") + "))",
                Boolean.class, mediaId, link, mediaId, mediaId, link, mediaId));
    }
}
