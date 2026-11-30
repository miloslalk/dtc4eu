package eu.dtc4eu.website.media.service;

import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** How a stored media object is served inline, to the public site and to the CMS alike. */
public final class MediaResponses {

    /**
     * Uploads are served from the site's own origin, so an SVG opened directly
     * could run its scripts there; the sandbox stops that (an {@code <img>} never
     * runs them anyway). PDFs are exempt: browsers refuse to show a sandboxed PDF.
     */
    public static final String MEDIA_SANDBOX =
            "default-src 'none'; img-src 'self' data:; style-src 'unsafe-inline'; sandbox";

    private MediaResponses() {
    }

    public static boolean needsSandbox(String contentType) {
        return !"application/pdf".equals(contentType);
    }

    public static ResponseEntity<InputStreamResource> inline(MediaService.StreamedMedia streamed, String cacheControl) {
        ResponseEntity.BodyBuilder response = ResponseEntity.ok();
        if (needsSandbox(streamed.asset().getContentType())) {
            response.header("Content-Security-Policy", MEDIA_SANDBOX);
        }
        return response
                .header(HttpHeaders.CACHE_CONTROL, cacheControl)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"" + streamed.asset().getFilename().replace("\"", "") + "\"")
                .contentType(MediaType.parseMediaType(streamed.asset().getContentType()))
                .body(streamed.resource());
    }
}
