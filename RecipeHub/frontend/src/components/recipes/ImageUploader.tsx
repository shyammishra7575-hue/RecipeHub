import { useEffect, useRef, useState } from 'react';
import { ImagePlus, Loader2, Trash2 } from 'lucide-react';
import { imageApi } from '../../api/endpoints';
import { errorMessage } from '../../api/client';
import { SafeImage } from '../ui/SafeImage';

const ACCEPT = ['image/jpeg', 'image/png', 'image/webp'];
const MAX_BYTES = 5 * 1024 * 1024;

interface Props {
  value?: string | null;
  onChange: (url: string | null) => void;
  label?: string;
  round?: boolean;
}

/**
 * Client-side checks (type, size) are only for fast feedback; the server re-validates
 * the file signature, size and type and decides the stored name.
 */
export function ImageUploader({ value, onChange, label = 'Photo', round = false }: Props) {
  const inputRef = useRef<HTMLInputElement>(null);
  const [preview, setPreview] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [uploading, setUploading] = useState(false);

  useEffect(() => () => { if (preview) URL.revokeObjectURL(preview); }, [preview]);

  const pick = async (file?: File) => {
    setError(null);
    if (!file) return;
    if (!ACCEPT.includes(file.type)) return setError('Use a JPEG, PNG or WebP image.');
    if (file.size > MAX_BYTES) return setError('Images must be 5 MB or smaller.');
    const local = URL.createObjectURL(file);
    setPreview(local);
    setUploading(true);
    try {
      const res = await imageApi.upload(file);
      onChange(res.url);
    } catch (e) {
      setError(errorMessage(e));
      setPreview(null);
    } finally {
      setUploading(false);
      if (inputRef.current) inputRef.current.value = '';
    }
  };

  const shown = preview ?? value;
  return (
    <div>
      <span className="label">{label}</span>
      <div className="flex items-center gap-4">
        <div className={`relative overflow-hidden bg-cream-200 ring-1 ring-cream-300 ${round ? 'h-20 w-20 rounded-full' : 'h-28 w-40 rounded-xl'}`}>
          <SafeImage src={shown} alt="Selected image preview" className="h-full w-full" />
          {uploading && (
            <div className="absolute inset-0 flex items-center justify-center bg-white/70">
              <Loader2 className="h-5 w-5 animate-spin text-forest-700" aria-label="Uploading" />
            </div>
          )}
        </div>
        <div className="flex flex-col gap-2">
          <input ref={inputRef} type="file" accept={ACCEPT.join(',')} className="sr-only" id={`upload-${label}`}
            onChange={(e) => pick(e.target.files?.[0])} disabled={uploading} />
          <label htmlFor={`upload-${label}`}
            className="inline-flex h-9 cursor-pointer items-center gap-2 rounded-xl bg-white px-3 text-sm font-medium ring-1 ring-cream-300 hover:ring-forest-500">
            <ImagePlus className="h-4 w-4" aria-hidden /> {shown ? 'Replace image' : 'Upload image'}
          </label>
          {shown && !uploading && (
            <button type="button" onClick={() => { setPreview(null); onChange(null); }}
              className="inline-flex items-center gap-1.5 text-sm text-ink-500 hover:text-red-600">
              <Trash2 className="h-3.5 w-3.5" aria-hidden /> Remove
            </button>
          )}
          <p className="text-xs text-ink-500">JPEG, PNG or WebP, up to 5 MB.</p>
        </div>
      </div>
      {error && <p role="alert" className="mt-2 text-sm text-red-600">{error}</p>}
    </div>
  );
}
