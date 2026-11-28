import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useAuth } from '../features/auth/AuthContext';
import { registerSchema, PASSWORD_HINT, type RegisterValues } from '../features/auth/authSchemas';
import { errorMessage } from '../api/client';
import { TextField } from '../components/ui/Field';
import { Button } from '../components/ui/Button';
import { useToast } from '../components/ui/Toast';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { AuthShell } from './LoginPage';

export function RegisterPage() {
  useDocumentTitle('Create account');
  const { register: signUp } = useAuth();
  const navigate = useNavigate();
  const toast = useToast();
  const [error, setError] = useState<string | null>(null);
  const { register, handleSubmit, formState: { errors, isSubmitting } } = useForm<RegisterValues>({ resolver: zodResolver(registerSchema), mode: 'onTouched' });

  const onSubmit = handleSubmit(async (v) => {
    setError(null);
    try {
      const user = await signUp(v);
      toast.success(`Welcome to RecipeHub, ${user.displayName}!`);
      navigate('/', { replace: true });
    } catch (e) {
      setError(errorMessage(e));
    }
  });

  return (
    <AuthShell title="Join RecipeHub" subtitle={<>Already have an account? <Link to="/login" className="font-medium text-forest-700 underline">Sign in</Link></>}>
      <form onSubmit={onSubmit} noValidate className="space-y-4">
        {error && <div role="alert" className="rounded-xl bg-red-50 p-3 text-sm text-red-700 ring-1 ring-red-100">{error}</div>}
        <TextField label="Display name" autoComplete="nickname" {...register('displayName')} error={errors.displayName?.message} />
        <TextField label="Email" type="email" autoComplete="email" {...register('email')} error={errors.email?.message} />
        <TextField label="Password" type="password" autoComplete="new-password" hint={PASSWORD_HINT} {...register('password')} error={errors.password?.message} />
        <TextField label="Confirm password" type="password" autoComplete="new-password" {...register('confirmPassword')} error={errors.confirmPassword?.message} />
        <Button type="submit" className="w-full" size="lg" loading={isSubmitting}>Create account</Button>
      </form>
    </AuthShell>
  );
}
