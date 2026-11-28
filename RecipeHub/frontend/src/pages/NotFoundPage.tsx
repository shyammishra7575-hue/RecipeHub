import { Link } from 'react-router-dom';
import { SearchX } from 'lucide-react';
import { useDocumentTitle } from '../hooks/useDocumentTitle';

interface Props {
  what?: string;
}

export default function NotFoundPage({ what }: Props) {
  useDocumentTitle('Not found');
  const label = what ?? 'page';
  return (
    <div className="mx-auto max-w-md px-4 py-24 text-center">
      <SearchX className="mx-auto mb-4 h-16 w-16 text-gray-400" aria-hidden />
      <h1 className="mb-2 text-3xl font-bold">404</h1>
      <p className="mb-6 text-gray-600">
        Sorry, the {label} you're looking for doesn't exist or has been removed.
      </p>
      <Link
        to="/"
        className="inline-flex items-center rounded-lg bg-orange-500 px-5 py-2.5 text-sm font-medium text-white hover:bg-orange-600 transition"
      >
        Back to home
      </Link>
    </div>
  );
}
