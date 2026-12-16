import React, { useEffect, useState } from 'react';
import { fetchProtectedMedia } from '../services/api';

// Files under /files/ need the bearer token, which <img> and <audio> cannot
// send, so they are fetched first and shown from a blob URL.
function useMediaUrl(src: string): { url: string | null; failed: boolean } {
  const [state, setState] = useState<{ src: string; url: string | null; failed: boolean }>({ src, url: null, failed: false });

  useEffect(() => {
    let cancelled = false;
    let objectUrl: string | null = null;
    fetchProtectedMedia(src)
      .then((blob) => {
        if (cancelled) return;
        objectUrl = URL.createObjectURL(blob);
        setState({ src, url: objectUrl, failed: false });
      })
      .catch(() => {
        if (!cancelled) setState({ src, url: null, failed: true });
      });
    return () => {
      cancelled = true;
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [src]);

  return state.src === src ? state : { url: null, failed: false };
}

export const AuthImage: React.FC<React.ImgHTMLAttributes<HTMLImageElement> & { src: string }> = ({ src, ...props }) => {
  const { url } = useMediaUrl(src);
  return url ? <img {...props} src={url} /> : <div className={props.className} />;
};

/** Playback only: recordings are made in the Android app. */
export const AuthAudio: React.FC<{ src: string }> = ({ src }) => {
  const { url, failed } = useMediaUrl(src);
  if (failed || src.startsWith('pending-audio:')) {
    return <p className="text-xs text-[#80868b] dark:text-[#9aa0a6]">🎙 —</p>;
  }
  return <audio controls preload="metadata" src={url ?? undefined} className="w-full h-9" onClick={(e) => e.stopPropagation()} />;
};
