import type {
  ApiErrorPayload,
  AuthResponse,
  LoginPayload,
  MessageResponse,
  RequestOtpPayload,
  RequestOtpResponse,
  ResetPasswordPayload,
  User,
  VerifyOtpPayload,
} from '../types/auth';

const API_BASE = import.meta.env.VITE_API_BASE_URL ?? '';

export class ApiError extends Error {
  readonly code: string;
  readonly status: number;
  readonly fieldErrors: Record<string, string>;

  constructor(status: number, payload: ApiErrorPayload) {
    super(payload.message || 'Request failed.');
    this.name = 'ApiError';
    this.status = status;
    this.code = payload.code || 'UNKNOWN_ERROR';
    this.fieldErrors = payload.fieldErrors ?? {};
  }
}

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const headers = new Headers(options.headers);
  if (options.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }

  let response: Response;
  try {
    response = await fetch(`${API_BASE}${path}`, {
      ...options,
      headers,
    });
  } catch {
    throw new ApiError(0, {
      code: 'NETWORK_ERROR',
      message: 'Cannot reach the server. Please make sure the backend is running.',
    });
  }

  if (!response.ok) {
    let payload: ApiErrorPayload = {
      code: 'REQUEST_FAILED',
      message: `Request failed with status ${response.status}.`,
    };
    try {
      payload = (await response.json()) as ApiErrorPayload;
    } catch {
      // keep fallback message
    }
    throw new ApiError(response.status, payload);
  }

  return (await response.json()) as T;
}

export const authApi = {
  requestSignupOtp(payload: RequestOtpPayload) {
    return request<RequestOtpResponse>('/api/auth/signup/request-otp', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },

  resendSignupOtp(challengeId: string) {
    return request<RequestOtpResponse>('/api/auth/signup/resend-otp', {
      method: 'POST',
      body: JSON.stringify({ challengeId }),
    });
  },

  verifySignupOtp(payload: VerifyOtpPayload) {
    return request<AuthResponse>('/api/auth/signup/verify-otp', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },

  requestPasswordResetOtp(email: string) {
    return request<RequestOtpResponse>('/api/auth/password-reset/request-otp', {
      method: 'POST',
      body: JSON.stringify({ email }),
    });
  },

  resendPasswordResetOtp(challengeId: string) {
    return request<RequestOtpResponse>('/api/auth/password-reset/resend-otp', {
      method: 'POST',
      body: JSON.stringify({ challengeId }),
    });
  },

  confirmPasswordReset(payload: ResetPasswordPayload) {
    return request<MessageResponse>('/api/auth/password-reset/confirm', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },

  login(payload: LoginPayload) {
    return request<AuthResponse>('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },

  me(accessToken: string) {
    return request<User>('/api/auth/me', {
      method: 'GET',
      headers: {
        Authorization: `Bearer ${accessToken}`,
      },
    });
  },
};
