import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { BookOpen, Eye, EyeOff, Flag, MessageSquare, Shield, Star, Users } from 'lucide-react';
import { adminApi } from '../api/endpoints';
import { errorMessage } from '../api/client';
import { Button } from '../components/ui/Button';
import { Badge } from '../components/ui/Chip';
import { EmptyState, ErrorState, Spinner } from '../components/ui/Feedback';
import { Pagination } from '../components/ui/Pagination';
import { ConfirmDialog, Dialog } from '../components/ui/Dialog';
import { TextAreaField } from '../components/ui/Field';
import { useToast } from '../components/ui/Toast';
import { useAuth } from '../features/auth/AuthContext';
import { useDebounce } from '../hooks/useDebounce';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { formatDate, timeAgo } from '../utils/format';
import type { AdminUser, RecipeSummary, Report } from '../types';

type Tab = 'reports' | 'users' | 'recipes';
type ReportStatus = Report['status'];
type ResolveAction = 'DISMISS' | 'HIDE_CONTENT' | 'DELETE_CONTENT';

export default function AdminDashboardPage() {
  useDocumentTitle('Admin');
  const [tab, setTab] = useState<Tab>('reports');
  const tabs: { key: Tab; label: string; icon: typeof Flag }[] = [
    { key: 'reports', label: 'Reports', icon: Flag },
    { key: 'users', label: 'Users', icon: Users },
    { key: 'recipes', label: 'Recipes', icon: BookOpen },
  ];

  return (
    <div className="container-page py-10">
      <h1 className="flex items-center gap-3 text-4xl"><Shield className="h-8 w-8 text-forest-700" aria-hidden /> Admin</h1>
      <p className="mt-1 text-ink-500">Moderate reports, manage accounts and control recipe visibility.</p>
      <Stats />
      <div role="tablist" aria-label="Admin sections" className="mt-10 flex gap-1 border-b border-cream-300">
        {tabs.map(({ key, label, icon: Icon }) => (
          <button key={key} role="tab" id={`tab-${key}`} aria-selected={tab === key} aria-controls={`panel-${key}`}
            onClick={() => setTab(key)}
            className={`-mb-px inline-flex items-center gap-2 border-b-2 px-4 py-2.5 text-sm font-medium transition ${tab === key ? 'border-forest-700 text-forest-700' : 'border-transparent text-ink-500 hover:text-ink-900'}`}>
            <Icon className="h-4 w-4" aria-hidden /> {label}
          </button>
        ))}
      </div>
      <div role="tabpanel" id={`panel-${tab}`} aria-labelledby={`tab-${tab}`} className="mt-6">
        {tab === 'reports' && <ReportsPanel />}
        {tab === 'users' && <UsersPanel />}
        {tab === 'recipes' && <RecipesPanel />}
      </div>
    </div>
  );
}

function Stats() {
  const q = useQuery({ queryKey: ['admin', 'stats'], queryFn: adminApi.stats });
  if (q.isPending) return <Spinner label="Loading stats" />;
  if (q.isError) return <div className="mt-6"><ErrorState message={errorMessage(q.error)} onRetry={() => q.refetch()} /></div>;
  const s = q.data;
  const cards = [
    { label: 'Users', value: s.users, sub: `${s.admins} admin${s.admins === 1 ? '' : 's'}`, icon: Users },
    { label: 'Recipes', value: s.recipes, sub: `${s.publishedRecipes} published · ${s.hiddenRecipes} hidden`, icon: BookOpen },
    { label: 'Reviews', value: s.reviews, sub: 'ratings left', icon: Star },
    { label: 'Comments', value: s.comments, sub: `${s.hiddenComments} hidden`, icon: MessageSquare },
    { label: 'Open reports', value: s.openReports, sub: s.openReports ? 'need a decision' : 'nothing waiting', icon: Flag },
  ];
  return (
    <dl className="mt-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
      {cards.map(({ label, value, sub, icon: Icon }) => (
        <div key={label} className="card p-4">
          <dt className="flex items-center gap-2 text-sm text-ink-500"><Icon className="h-4 w-4" aria-hidden /> {label}</dt>
          <dd className="mt-1 font-display text-3xl">{value}</dd>
          <dd className="text-xs text-ink-500">{sub}</dd>
        </div>
      ))}
    </dl>
  );
}

const ACTION_COPY: Record<ResolveAction, { label: string; title: string; text: string; danger?: boolean }> = {
  DISMISS: { label: 'Dismiss', title: 'Dismiss this report?', text: 'No action is taken on the content. The report is closed as dismissed.' },
  HIDE_CONTENT: { label: 'Hide content', title: 'Hide the reported content?', text: 'The content is hidden from the public. The author is notified and an admin can unhide it later.' },
  DELETE_CONTENT: { label: 'Delete content', title: 'Delete the reported content?', text: 'This permanently deletes the content. It cannot be undone.', danger: true },
};

function ReportsPanel() {
  const qc = useQueryClient();
  const toast = useToast();
  const [status, setStatus] = useState<ReportStatus>('OPEN');
  const [page, setPage] = useState(0);
  const [pending, setPending] = useState<{ report: Report; action: ResolveAction } | null>(null);
  const [note, setNote] = useState('');

  const q = useQuery({ queryKey: ['admin', 'reports', status, page], queryFn: () => adminApi.reports(status, page) });
  const resolve = useMutation({
    mutationFn: ({ id, action }: { id: number; action: ResolveAction }) => adminApi.resolveReport(id, action, note.trim() || undefined),
    onSuccess: () => {
      toast.success('Report resolved');
      qc.invalidateQueries({ queryKey: ['admin'] });
      qc.invalidateQueries({ queryKey: ['recipes'] });
      setPending(null);
      setNote('');
    },
    onError: (e) => toast.error(errorMessage(e)),
  });

  return (
    <div>
      <div className="flex items-center gap-2">
        <label htmlFor="report-status" className="text-sm font-medium text-ink-700">Show</label>
        <select id="report-status" className="input w-auto" value={status}
          onChange={(e) => { setStatus(e.target.value as ReportStatus); setPage(0); }}>
          <option value="OPEN">Open</option>
          <option value="RESOLVED">Resolved</option>
          <option value="DISMISSED">Dismissed</option>
        </select>
      </div>
      <div className="mt-4">
        {q.isPending ? <Spinner label="Loading reports" /> : q.isError ? (
          <ErrorState message={errorMessage(q.error)} onRetry={() => q.refetch()} />
        ) : q.data.content.length === 0 ? (
          <EmptyState icon={<Flag className="h-6 w-6" aria-hidden />} title={`No ${status.toLowerCase()} reports`} />
        ) : (
          <ul className="space-y-3">
            {q.data.content.map((r) => (
              <li key={r.id} className="card p-4">
                <div className="flex flex-wrap items-center gap-2 text-sm">
                  <Badge tone={r.status === 'OPEN' ? 'orange' : r.status === 'RESOLVED' ? 'green' : 'neutral'}>{r.status}</Badge>
                  <Badge>{r.targetType}</Badge>
                  <span className="text-ink-500">Reported by {r.reporterName} · {timeAgo(r.createdAt)}</span>
                </div>
                <p className="mt-2 text-sm"><span className="font-medium">Reason:</span> {r.reason}</p>
                {r.targetPreview && <blockquote className="mt-2 border-l-2 border-cream-300 pl-3 text-sm italic text-ink-500">{r.targetPreview}</blockquote>}
                {r.targetLink && <Link to={r.targetLink} className="mt-2 inline-block text-sm font-medium text-forest-700 hover:underline">Open in context</Link>}
                {r.resolution && <p className="mt-2 text-xs text-ink-500">Resolution: {r.resolution}{r.resolvedAt ? ` (${formatDate(r.resolvedAt)})` : ''}</p>}
                {r.status === 'OPEN' && (
                  <div className="mt-3 flex flex-wrap gap-2">
                    {(Object.keys(ACTION_COPY) as ResolveAction[]).map((a) => (
                      <Button key={a} size="sm" variant={a === 'DELETE_CONTENT' ? 'danger' : a === 'HIDE_CONTENT' ? 'secondary' : 'ghost'}
                        onClick={() => setPending({ report: r, action: a })}>
                        {ACTION_COPY[a].label}
                      </Button>
                    ))}
                  </div>
                )}
              </li>
            ))}
          </ul>
        )}
        <Pagination page={page} totalPages={q.data?.totalPages ?? 0} onChange={setPage} />
      </div>

      <Dialog open={pending !== null} title={pending ? ACTION_COPY[pending.action].title : ''}
        onClose={() => { setPending(null); setNote(''); }}
        footer={pending && (
          <>
            <Button variant="secondary" onClick={() => { setPending(null); setNote(''); }} disabled={resolve.isPending}>Cancel</Button>
            <Button variant={ACTION_COPY[pending.action].danger ? 'danger' : 'primary'} loading={resolve.isPending}
              onClick={() => resolve.mutate({ id: pending.report.id, action: pending.action })}>
              {ACTION_COPY[pending.action].label}
            </Button>
          </>
        )}>
        {pending && (
          <div className="space-y-3">
            <p>{ACTION_COPY[pending.action].text}</p>
            {pending.action === 'HIDE_CONTENT' && pending.report.targetType === 'REVIEW' && (
              <p className="font-medium text-red-700">Reviews can't be hidden, so this permanently removes the review.</p>
            )}
            <TextAreaField label="Note (optional, saved with the report)" rows={2} maxLength={300} value={note} onChange={(e) => setNote(e.target.value)} />
          </div>
        )}
      </Dialog>
    </div>
  );
}

function UsersPanel() {
  const qc = useQueryClient();
  const toast = useToast();
  const { user: me } = useAuth();
  const [search, setSearch] = useState('');
  const debounced = useDebounce(search.trim(), 300);
  const [page, setPage] = useState(0);
  const [pending, setPending] = useState<{ user: AdminUser; change: { enabled?: boolean; role?: 'USER' | 'ADMIN' }; text: string } | null>(null);

  const q = useQuery({ queryKey: ['admin', 'users', debounced, page], queryFn: () => adminApi.users(debounced || undefined, page) });
  const update = useMutation({
    mutationFn: ({ id, change }: { id: number; change: { enabled?: boolean; role?: 'USER' | 'ADMIN' } }) => adminApi.updateUser(id, change),
    onSuccess: () => { toast.success('User updated'); qc.invalidateQueries({ queryKey: ['admin'] }); setPending(null); },
    onError: (e) => toast.error(errorMessage(e)),
  });

  return (
    <div>
      <label htmlFor="user-search" className="sr-only">Search users</label>
      <input id="user-search" type="search" className="input max-w-sm" placeholder="Search by name or email"
        value={search} onChange={(e) => { setSearch(e.target.value); setPage(0); }} />
      <div className="mt-4">
        {q.isPending ? <Spinner label="Loading users" /> : q.isError ? (
          <ErrorState message={errorMessage(q.error)} onRetry={() => q.refetch()} />
        ) : q.data.content.length === 0 ? (
          <EmptyState icon={<Users className="h-6 w-6" aria-hidden />} title="No users found" />
        ) : (
          <div className="card overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="bg-cream-50 text-ink-500">
                <tr><th className="px-4 py-3 font-medium">User</th><th className="px-4 py-3 font-medium">Role</th><th className="px-4 py-3 font-medium">Status</th><th className="px-4 py-3 font-medium">Joined</th><th className="px-4 py-3 font-medium"><span className="sr-only">Actions</span></th></tr>
              </thead>
              <tbody className="divide-y divide-cream-200">
                {q.data.content.map((u) => {
                  const self = u.id === me?.id;
                  return (
                    <tr key={u.id}>
                      <td className="px-4 py-3"><div className="font-medium">{u.displayName}{self && ' (you)'}</div><div className="text-xs text-ink-500">{u.email}</div></td>
                      <td className="px-4 py-3"><Badge tone={u.role === 'ADMIN' ? 'purple' : 'neutral'}>{u.role}</Badge></td>
                      <td className="px-4 py-3"><Badge tone={u.enabled ? 'green' : 'red'}>{u.enabled ? 'Active' : 'Disabled'}</Badge></td>
                      <td className="px-4 py-3 text-ink-500">{formatDate(u.createdAt)}</td>
                      <td className="px-4 py-3">
                        {self ? <span className="text-xs text-ink-500">You can't change your own account here</span> : (
                          <div className="flex flex-wrap justify-end gap-1">
                            <Button size="sm" variant={u.enabled ? 'ghost' : 'secondary'}
                              onClick={() => setPending({ user: u, change: { enabled: !u.enabled }, text: u.enabled ? `Disable ${u.displayName}? They are signed out and can't sign in until re-enabled.` : `Re-enable ${u.displayName}?` })}>
                              {u.enabled ? 'Disable' : 'Enable'}
                            </Button>
                            <Button size="sm" variant="ghost"
                              onClick={() => setPending({ user: u, change: { role: u.role === 'ADMIN' ? 'USER' : 'ADMIN' }, text: u.role === 'ADMIN' ? `Remove admin rights from ${u.displayName}?` : `Make ${u.displayName} an admin? Admins can moderate content and manage every account.` })}>
                              {u.role === 'ADMIN' ? 'Make user' : 'Make admin'}
                            </Button>
                          </div>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
        <Pagination page={page} totalPages={q.data?.totalPages ?? 0} onChange={setPage} />
      </div>
      <ConfirmDialog open={pending !== null} title="Change account?" message={pending?.text ?? ''}
        danger={pending?.change.enabled === false} loading={update.isPending}
        onCancel={() => setPending(null)}
        onConfirm={() => pending && update.mutate({ id: pending.user.id, change: pending.change })} />
    </div>
  );
}

function RecipesPanel() {
  const qc = useQueryClient();
  const toast = useToast();
  const [hiddenOnly, setHiddenOnly] = useState(false);
  const [page, setPage] = useState(0);
  const [target, setTarget] = useState<RecipeSummary | null>(null);
  const [reason, setReason] = useState('');

  const q = useQuery({ queryKey: ['admin', 'recipes', hiddenOnly, page], queryFn: () => adminApi.recipes(hiddenOnly ? true : undefined, page) });
  const toggle = useMutation({
    mutationFn: (r: RecipeSummary) => adminApi.setRecipeHidden(r.id, !r.hidden, reason.trim() || undefined),
    onSuccess: (r) => {
      toast.success(r.hidden ? 'Recipe hidden' : 'Recipe visible again');
      qc.invalidateQueries({ queryKey: ['admin'] });
      qc.invalidateQueries({ queryKey: ['recipes'] });
      qc.invalidateQueries({ queryKey: ['recipe'] });
      setTarget(null);
      setReason('');
    },
    onError: (e) => toast.error(errorMessage(e)),
  });
  const close = () => { setTarget(null); setReason(''); };

  return (
    <div>
      <label className="inline-flex items-center gap-2 text-sm">
        <input type="checkbox" checked={hiddenOnly} onChange={(e) => { setHiddenOnly(e.target.checked); setPage(0); }} className="h-4 w-4 accent-forest-700" />
        Hidden recipes only
      </label>
      <div className="mt-4">
        {q.isPending ? <Spinner label="Loading recipes" /> : q.isError ? (
          <ErrorState message={errorMessage(q.error)} onRetry={() => q.refetch()} />
        ) : q.data.content.length === 0 ? (
          <EmptyState icon={<BookOpen className="h-6 w-6" aria-hidden />} title={hiddenOnly ? 'No hidden recipes' : 'No recipes yet'} />
        ) : (
          <ul className="card divide-y divide-cream-200">
            {q.data.content.map((r) => (
              <li key={r.id} className="flex flex-col gap-3 p-4 sm:flex-row sm:items-center">
                <div className="min-w-0 flex-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <Link to={`/recipes/${r.id}/${r.slug}`} className="truncate font-display text-lg hover:underline">{r.title}</Link>
                    <Badge tone={r.status === 'PUBLISHED' ? 'green' : 'neutral'}>{r.status === 'PUBLISHED' ? 'Published' : 'Draft'}</Badge>
                    {r.hidden && <Badge tone="red">Hidden</Badge>}
                    {r.aiGenerated && <Badge tone="purple">AI-assisted</Badge>}
                  </div>
                  <p className="mt-1 text-sm text-ink-500">by {r.author.displayName} · {formatDate(r.createdAt)}</p>
                </div>
                <Button size="sm" variant={r.hidden ? 'secondary' : 'ghost'} onClick={() => setTarget(r)}>
                  {r.hidden ? <><Eye className="h-3.5 w-3.5" aria-hidden /> Unhide</> : <><EyeOff className="h-3.5 w-3.5" aria-hidden /> Hide</>}
                </Button>
              </li>
            ))}
          </ul>
        )}
        <Pagination page={page} totalPages={q.data?.totalPages ?? 0} onChange={setPage} />
      </div>
      <Dialog open={target !== null} title={target?.hidden ? 'Make this recipe visible again?' : 'Hide this recipe?'} onClose={close}
        footer={target && (
          <>
            <Button variant="secondary" onClick={close} disabled={toggle.isPending}>Cancel</Button>
            <Button loading={toggle.isPending} onClick={() => toggle.mutate(target)}>{target.hidden ? 'Unhide' : 'Hide recipe'}</Button>
          </>
        )}>
        {target && (target.hidden ? (
          <p>“{target.title}” will be visible to everyone again.</p>
        ) : (
          <div className="space-y-3">
            <p>“{target.title}” will be hidden from search and its page. The author still sees it, with your reason.</p>
            <TextAreaField label="Reason shown to the author" rows={2} maxLength={300} value={reason} onChange={(e) => setReason(e.target.value)} />
          </div>
        ))}
      </Dialog>
    </div>
  );
}
