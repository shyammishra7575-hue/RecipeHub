import { useEffect, useRef, useState } from 'react';
import { Link, NavLink, useLocation, useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Bell, BookHeart, ChefHat, LogOut, Menu, NotebookPen, Plus, Shield, Sparkles, User as UserIcon, X } from 'lucide-react';
import { useAuth } from '../features/auth/AuthContext';
import { notificationApi } from '../api/endpoints';
import { Avatar } from '../components/ui/SafeImage';
import { Button } from '../components/ui/Button';
import { useToast } from '../components/ui/Toast';

const linkCls = ({ isActive }: { isActive: boolean }) =>
  `rounded-lg px-3 py-2 text-sm font-medium transition-colors ${isActive ? 'bg-cream-200 text-ink-900' : 'text-ink-700 hover:bg-cream-200/70 hover:text-ink-900'}`;

export function Navbar() {
  const { user, isAdmin, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const toast = useToast();
  const [mobileOpen, setMobileOpen] = useState(false);
  const [menuOpen, setMenuOpen] = useState(false);
  const menuRef = useRef<HTMLDivElement>(null);

  const unread = useQuery({
    queryKey: ['notifications', 'unread'],
    queryFn: notificationApi.unreadCount,
    enabled: !!user,
    refetchInterval: 60_000,
  });
  const unreadCount = unread.data?.count ?? 0;

  useEffect(() => {
    setMobileOpen(false);
    setMenuOpen(false);
  }, [location.pathname]);

  useEffect(() => {
    if (!menuOpen) return;
    const onDoc = (e: MouseEvent) => {
      if (menuRef.current && !menuRef.current.contains(e.target as Node)) setMenuOpen(false);
    };
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && setMenuOpen(false);
    document.addEventListener('mousedown', onDoc);
    document.addEventListener('keydown', onKey);
    return () => {
      document.removeEventListener('mousedown', onDoc);
      document.removeEventListener('keydown', onKey);
    };
  }, [menuOpen]);

  const doLogout = async () => {
    try {
      await logout();
      toast.success('You have been signed out.');
      navigate('/');
    } catch {
      toast.error('Sign out failed on the server, but your local session was cleared.');
    }
  };

  return (
    <header className="sticky top-0 z-40 border-b border-cream-300/70 bg-cream-100/85 backdrop-blur-md">
      <a href="#main" className="sr-only focus:not-sr-only focus:absolute focus:left-4 focus:top-3 focus:rounded-lg focus:bg-white focus:px-3 focus:py-2">
        Skip to content
      </a>
      <div className="container-page flex h-16 items-center gap-4">
        <Link to="/" className="flex items-center gap-2" aria-label="RecipeHub home">
          <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-forest-700 text-white">
            <ChefHat className="h-5 w-5" aria-hidden />
          </span>
          <span className="font-display text-xl font-semibold tracking-tight">RecipeHub</span>
        </Link>

        <nav aria-label="Main" className="ml-4 hidden items-center gap-1 md:flex">
          <NavLink to="/explore" className={linkCls}>Explore</NavLink>
          <NavLink to="/ai" className={linkCls}>
            <span className="inline-flex items-center gap-1.5"><Sparkles className="h-4 w-4 text-terracotta-500" aria-hidden />AI Assistant</span>
          </NavLink>
          {user && <NavLink to="/my-recipes" className={linkCls}>My Recipes</NavLink>}
          {user && <NavLink to="/favorites" className={linkCls}>Favorites</NavLink>}
        </nav>

        <div className="ml-auto flex items-center gap-2">
          {user ? (
            <>
              <Button size="sm" className="hidden sm:inline-flex" onClick={() => navigate('/recipes/new')}>
                <Plus className="h-4 w-4" aria-hidden /> New recipe
              </Button>
              <Link to="/notifications" className="relative rounded-lg p-2 text-ink-700 hover:bg-cream-200"
                aria-label={unreadCount > 0 ? `Notifications, ${unreadCount} unread` : 'Notifications'}>
                <Bell className="h-5 w-5" aria-hidden />
                {unreadCount > 0 && (
                  <span className="absolute -right-0.5 -top-0.5 flex h-5 min-w-5 items-center justify-center rounded-full bg-terracotta-500 px-1 text-[11px] font-semibold text-white">
                    {unreadCount > 99 ? '99+' : unreadCount}
                  </span>
                )}
              </Link>
              <div className="relative hidden md:block" ref={menuRef}>
                <button onClick={() => setMenuOpen((o) => !o)} aria-haspopup="menu" aria-expanded={menuOpen}
                  className="flex items-center gap-2 rounded-full p-0.5 pr-3 hover:bg-cream-200" aria-label="Account menu">
                  <Avatar name={user.displayName} src={user.avatarUrl} size={32} />
                  <span className="max-w-32 truncate text-sm font-medium">{user.displayName}</span>
                </button>
                {menuOpen && (
                  <div role="menu" className="absolute right-0 mt-2 w-56 overflow-hidden rounded-xl bg-white py-1 shadow-[var(--shadow-card-hover)] ring-1 ring-cream-300">
                    <div className="border-b border-cream-200 px-4 py-2.5">
                      <p className="truncate text-sm font-medium">{user.displayName}</p>
                      <p className="truncate text-xs text-ink-500">{user.email}</p>
                    </div>
                    <MenuLink to="/profile" icon={<UserIcon className="h-4 w-4" />}>Profile</MenuLink>
                    <MenuLink to="/my-recipes" icon={<NotebookPen className="h-4 w-4" />}>My recipes</MenuLink>
                    <MenuLink to="/favorites" icon={<BookHeart className="h-4 w-4" />}>Favorites</MenuLink>
                    {isAdmin && <MenuLink to="/admin" icon={<Shield className="h-4 w-4" />}>Admin dashboard</MenuLink>}
                    <button role="menuitem" onClick={doLogout} className="flex w-full items-center gap-2.5 px-4 py-2 text-left text-sm text-ink-700 hover:bg-cream-100">
                      <LogOut className="h-4 w-4" aria-hidden /> Sign out
                    </button>
                  </div>
                )}
              </div>
            </>
          ) : (
            <div className="hidden items-center gap-2 md:flex">
              <Button variant="ghost" size="sm" onClick={() => navigate('/login')}>Sign in</Button>
              <Button size="sm" onClick={() => navigate('/register')}>Join RecipeHub</Button>
            </div>
          )}
          <button className="rounded-lg p-2 text-ink-700 hover:bg-cream-200 md:hidden" onClick={() => setMobileOpen((o) => !o)}
            aria-expanded={mobileOpen} aria-controls="mobile-nav" aria-label={mobileOpen ? 'Close menu' : 'Open menu'}>
            {mobileOpen ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
          </button>
        </div>
      </div>

      {mobileOpen && (
        <nav id="mobile-nav" aria-label="Mobile" className="border-t border-cream-300 bg-cream-50 md:hidden">
          <div className="container-page flex flex-col gap-1 py-3">
            <NavLink to="/explore" className={linkCls}>Explore</NavLink>
            <NavLink to="/ai" className={linkCls}>AI Assistant</NavLink>
            {user ? (
              <>
                <NavLink to="/recipes/new" className={linkCls}>New recipe</NavLink>
                <NavLink to="/my-recipes" className={linkCls}>My Recipes</NavLink>
                <NavLink to="/favorites" className={linkCls}>Favorites</NavLink>
                <NavLink to="/notifications" className={linkCls}>Notifications{unreadCount > 0 ? ` (${unreadCount})` : ''}</NavLink>
                <NavLink to="/profile" className={linkCls}>Profile</NavLink>
                {isAdmin && <NavLink to="/admin" className={linkCls}>Admin dashboard</NavLink>}
                <button onClick={doLogout} className="rounded-lg px-3 py-2 text-left text-sm font-medium text-ink-700 hover:bg-cream-200">Sign out</button>
              </>
            ) : (
              <>
                <NavLink to="/login" className={linkCls}>Sign in</NavLink>
                <NavLink to="/register" className={linkCls}>Join RecipeHub</NavLink>
              </>
            )}
          </div>
        </nav>
      )}
    </header>
  );
}

function MenuLink({ to, icon, children }: { to: string; icon: React.ReactNode; children: React.ReactNode }) {
  return (
    <Link role="menuitem" to={to} className="flex items-center gap-2.5 px-4 py-2 text-sm text-ink-700 hover:bg-cream-100">
      <span aria-hidden className="text-ink-500">{icon}</span>
      {children}
    </Link>
  );
}
