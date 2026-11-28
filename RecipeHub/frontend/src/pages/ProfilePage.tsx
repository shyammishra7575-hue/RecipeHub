import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Controller, useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { useMutation } from '@tanstack/react-query';
import { useAuth } from '../features/auth/AuthContext';
import { changePasswordSchema, PASSWORD_HINT, type ChangePasswordValues } from '../features/auth/authSchemas';
import { userApi } from '../api/endpoints';
import { errorMessage } from '../api/client';
import { TextAreaField, TextField } from '../components/ui/Field';
import { Button } from '../components/ui/Button';
import { ImageUploader } from '../components/recipes/ImageUploader';
import { useToast } from '../components/ui/Toast';
import { formatDate } from '../utils/format';
import { useDocumentTitle } from '../hooks/useDocumentTitle';

const profileSchema = z.object({
  displayName: z.string().trim().min(2, 'Display name must be 2-50 characters').max(50, 'Display name must be 2-50 characters'),
  bio: z.string().trim().max(500, 'Bio must be 500 characters or fewer'),
  avatarUrl: z.string(),
});
type ProfileValues = z.infer<typeof profileSchema>;

export function ProfilePage() {
  useDocumentTitle('Your profile');
  const { user, setUser } = useAuth();
  const toast = useToast();
  const [profileError, setProfileError] = useState<string | null>(null);
  const [pwError, setPwError] = useState<string | null>(null);

  const profileForm = useForm<ProfileValues>({
    resolver: zodResolver(profileSchema),
    defaultValues: { displayName: user!.displayName, bio: user!.bio ?? '', avatarUrl: user!.avatarUrl ?? '' },
  });
  const pwForm = useForm<ChangePasswordValues>({ resolver: zodResolver(changePasswordSchema) });

  const saveProfile = useMutation({
    mutationFn: (v: ProfileValues) => userApi.updateProfile({ displayName: v.displayName.trim(), bio: v.bio.trim() || null, avatarUrl: v.avatarUrl || null }),
    onSuccess: (u) => { setUser(u); setProfileError(null); toast.success('Profile saved.'); profileForm.reset({ displayName: u.displayName, bio: u.bio ?? '', avatarUrl: u.avatarUrl ?? '' }); },
    onError: (e) => setProfileError(errorMessage(e)),
  });
  const changePw = useMutation({
    mutationFn: (v: ChangePasswordValues) => userApi.changePassword(v),
    onSuccess: () => { setPwError(null); pwForm.reset({ currentPassword: '', newPassword: '', confirmPassword: '' }); toast.success('Password changed. Other devices have been signed out.'); },
    onError: (e) => setPwError(errorMessage(e)),
  });

  const pe = profileForm.formState.errors;
  const we = pwForm.formState.errors;

  return (
    <div className="container-page max-w-3xl space-y-8 py-10">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-4xl">Your profile</h1>
          <p className="mt-1 text-sm text-ink-500">{user!.email} · member since {formatDate(user!.createdAt)}{user!.role === 'ADMIN' ? ' · Administrator' : ''}</p>
        </div>
        <Link to={`/users/${user!.id}`} className="text-sm font-medium text-forest-700 underline">View public profile</Link>
      </div>

      <form className="card space-y-5 p-6" noValidate onSubmit={profileForm.handleSubmit((v) => saveProfile.mutate(v))}>
        <h2 className="text-xl">Profile details</h2>
        {profileError && <p role="alert" className="rounded-xl bg-red-50 p-3 text-sm text-red-700">{profileError}</p>}
        <Controller control={profileForm.control} name="avatarUrl" render={({ field }) => (
          <ImageUploader label="Avatar" round value={field.value || null} onChange={(url) => field.onChange(url ?? '')} />
        )} />
        <TextField label="Display name" {...profileForm.register('displayName')} error={pe.displayName?.message} />
        <TextAreaField label="Bio" rows={3} maxLength={500} placeholder="Tell people what you like to cook" {...profileForm.register('bio')} error={pe.bio?.message} />
        <Button type="submit" loading={saveProfile.isPending}>Save profile</Button>
      </form>

      <form className="card space-y-5 p-6" noValidate onSubmit={pwForm.handleSubmit((v) => changePw.mutate(v))}>
        <h2 className="text-xl">Change password</h2>
        {pwError && <p role="alert" className="rounded-xl bg-red-50 p-3 text-sm text-red-700">{pwError}</p>}
        <TextField label="Current password" type="password" autoComplete="current-password" {...pwForm.register('currentPassword')} error={we.currentPassword?.message} />
        <TextField label="New password" type="password" autoComplete="new-password" hint={PASSWORD_HINT} {...pwForm.register('newPassword')} error={we.newPassword?.message} />
        <TextField label="Confirm new password" type="password" autoComplete="new-password" {...pwForm.register('confirmPassword')} error={we.confirmPassword?.message} />
        <Button type="submit" variant="secondary" loading={changePw.isPending}>Change password</Button>
      </form>
    </div>
  );
}
