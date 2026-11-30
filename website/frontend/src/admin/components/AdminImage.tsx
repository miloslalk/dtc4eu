import { useEffect, useState } from 'react';
import { adminApi } from '../../lib/api';

/**
 * An image from the media library, loaded through the signed-in CMS endpoint:
 * the public one serves only media that published content uses, so drafts'
 * images would not show there.
 */
export function AdminImage({ mediaId, alt, className }: { mediaId: number; alt: string; className?: string }) {
  const [src, setSrc] = useState<string | null>(null);

  useEffect(() => {
    let objectUrl: string | null = null;
    let cancelled = false;
    adminApi.get<Blob>(`/media/${mediaId}/content`, { responseType: 'blob' })
      .then((response) => {
        if (cancelled) return;
        objectUrl = URL.createObjectURL(response.data);
        setSrc(objectUrl);
      })
      .catch(() => setSrc(null));
    return () => {
      cancelled = true;
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [mediaId]);

  return src
    ? <img src={src} alt={alt} className={className} />
    : <span aria-hidden className={`block bg-neutral-100 ${className ?? ''}`} />;
}
