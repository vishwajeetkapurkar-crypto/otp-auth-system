export interface RequestOtpPayload {
  email: string;
  password: string;
  confirmPassword: string;
}

export interface RequestOtpResponse {
  challengeId: string;
  maskedEmail: string;
  expiresInSeconds: number;
  resendCooldownSeconds: number;
  maxAttempts: number;
  message: string;
}

export interface VerifyOtpPayload {
  challengeId: string;
  otp: string;
}

export interface ResetPasswordPayload {
  challengeId: string;
  otp: string;
  newPassword: string;
  confirmPassword: string;
}

export interface MessageResponse {
  message: string;
}

export interface LoginPayload {
  email: string;
  password: string;
}

export interface User {
  id: string;
  email: string;
  verified: boolean;
  createdAt: string;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
  user: User;
}

export interface ApiErrorPayload {
  code: string;
  message: string;
  fieldErrors?: Record<string, string>;
  timestamp?: string;
}
