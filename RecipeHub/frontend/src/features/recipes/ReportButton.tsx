import { useState } from 'react';
import { Flag } from 'lucide-react';
import { useMutation } from '@tanstack/react-query';
import { reportApi } from '../../api/endpoints';
import { errorMessage } from '../../api/client';
import { Dialog } from '../../components/ui/Dialog';
import { Button } from '../../components/ui/Button';
import { TextAreaField } from '../../components/ui/Field';
import { useToast } from '../../components/ui/Toast';
import { useAuth } from '../auth/AuthContext';

export function ReportButton({ targetType, targetId, compact }: { targetType: 'RECIPE' | 'COMMENT' | 'REVIEW'; targetId: number; compact?: boolean }) {
  const { user } = useAuth();
  const toast = useToast();
  const [open, setOpen] = useState(false);
  const [reason, setReason] = useState('');
  const [error, setError] = useState<string | null>(null);
  const m = useMutation({
    mutationFn: () => reportApi.create(targetType, targetId, reason.trim()),
    onSuccess: () => {
      toast.success('Thanks. A moderator will review your report.');
      setOpen(false);
      setReason('');
    },
    onError: (e) => setError(errorMessage(e)),
  });
  if (!user) return null;
  const what = targetType.toLowerCase();
  const submit = () => {
    if (reason.trim().length < 5) return setError('Please describe the problem in at least 5 characters.');
    setError(null);
    m.mutate();
  };
  return (
    <>
      <button onClick={() => setOpen(true)} className={`inline-flex items-center gap-1 text-ink-500 hover:text-red-600 ${compact ? 'text-xs' : 'text-sm'}`}
        aria-label={`Report this ${what}`}>
        <Flag className={compact ? 'h-3 w-3' : 'h-4 w-4'} aria-hidden /> Report
      </button>
      <Dialog open={open} title={`Report this ${what}`} onClose={() => setOpen(false)}
        footer={<>
          <Button variant="secondary" onClick={() => setOpen(false)}>Cancel</Button>
          <Button variant="danger" onClick={submit} loading={m.isPending}>Send report</Button>
        </>}>
        <p className="mb-3">Tell the moderators what is wrong. Reports are private.</p>
        <TextAreaField label="Reason" value={reason} onChange={(e) => setReason(e.target.value)} maxLength={500} rows={3} error={error ?? undefined} />
      </Dialog>
    </>
  );
}
