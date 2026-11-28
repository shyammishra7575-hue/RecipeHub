import { Link } from 'react-router-dom';
import { ShieldX } from 'lucide-react';
import { useDocumentTitle } from '../hooks/useDocumentTitle';

interface Props {
  message?: string;
}

export default function AccessDeniedPage({ message }: Props) {
  useDocumentTitle('Access denied');
  return (
    <div className="mx-auto max-w-md px-4 py-24 text-center">
      <ShieldX className="mx-auto mb-4 h-16 w-16 text-red-400" aria-hidden />
      <h1 className="mb-2 text-3xl font-bold">Access denied</h1>
      <p className="mb-6 text-gray-600">
        {message ?? "You don't have permission to view this page."}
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
