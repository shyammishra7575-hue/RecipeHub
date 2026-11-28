import { useState } from 'react';
import { UtensilsCrossed } from 'lucide-react';

/** Image that falls back to a branded placeholder when the URL is missing or broken. */
export function SafeImage({ src, alt, className = '' }: { src?: string | null; alt: string; className?: string }) {
  const [failed, setFailed] = useState(false);
  if (!src || failed) {
    return (
      <div role="img" aria-label={alt} className={`flex items-center justify-center bg-gradient-to-br from-cream-200 via-cream-100 to-terracotta-50 ${className}`}>
        <UtensilsCrossed className="h-10 w-10 text-cream-300" aria-hidden />
      </div>
    );
  }
  return <img src={src} alt={alt} loading="lazy" onError={() => setFailed(true)} className={`object-cover ${className}`} />;
}

export function Avatar({ name, src, size = 36 }: { name: string; src?: string | null; size?: number }) {
  const [failed, setFailed] = useState(false);
  const initials = name.split(/\s+/).filter(Boolean).slice(0, 2).map((p) => p[0]!.toUpperCase()).join('');
  if (src && !failed) {
    return <img src={src} alt="" onError={() => setFailed(true)} style={{ width: size, height: size }} className="rounded-full object-cover ring-2 ring-white" />;
  }
  return (
    <span aria-hidden style={{ width: size, height: size, fontSize: size * 0.38 }}
      className="inline-flex items-center justify-center rounded-full bg-forest-100 font-semibold text-forest-700 ring-2 ring-white">
      {initials}
    </span>
  );
}
