import { z } from 'zod';

export const PASSWORD_RULE = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z0-9]).{8,72}$/;
export const PASSWORD_HINT = '8-72 characters with upper and lower case letters, a number and a symbol.';

export const loginSchema = z.object({
  email: z.string().trim().min(1, 'Email is required').email('Enter a valid email address'),
  password: z.string().min(1, 'Password is required').max(72, 'Password is too long'),
});
export type LoginValues = z.infer<typeof loginSchema>;

export const registerSchema = z.object({
  displayName: z.string().trim().min(2, 'Display name must be 2-50 characters').max(50, 'Display name must be 2-50 characters'),
  email: z.string().trim().min(1, 'Email is required').email('Enter a valid email address').max(254),
  password: z.string().regex(PASSWORD_RULE, PASSWORD_HINT),
  confirmPassword: z.string().min(1, 'Confirm your password'),
}).refine((v) => v.password === v.confirmPassword, { message: 'Passwords do not match', path: ['confirmPassword'] });
export type RegisterValues = z.infer<typeof registerSchema>;

export const changePasswordSchema = z.object({
  currentPassword: z.string().min(1, 'Enter your current password'),
  newPassword: z.string().regex(PASSWORD_RULE, PASSWORD_HINT),
  confirmPassword: z.string().min(1, 'Confirm your new password'),
}).refine((v) => v.newPassword === v.confirmPassword, { message: 'Passwords do not match', path: ['confirmPassword'] });
export type ChangePasswordValues = z.infer<typeof changePasswordSchema>;
