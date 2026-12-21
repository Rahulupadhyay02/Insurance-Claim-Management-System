import type {
  AuditLog, AuthResponse, Claim, ClaimDocument, ClaimStatus, Customer, CustomerStats,
  Page, Policy, PolicyStatus, RiskLevel, Role, Stats, TimelineEvent, User,
} from './types';

/**
 * Small fetch wrapper.
 * - Base URL is relative ("/api") so there is no hard-coded server address.
 *   Set VITE_API_URL only if the API lives on another domain.
 * - Adds the JWT, turns error bodies into readable messages, and logs the
 *   user out when the server says the token is no longer valid.
 */
const BASE = (import.meta.env.VITE_API_URL ?? '') + '/api';
const TOKEN_KEY = 'claimdesk.token';

// sessionStorage: the token disappears when the tab closes.
export const tokenStore = {
  get: () => sessionStorage.getItem(TOKEN_KEY),
  set: (t: string) => sessionStorage.setItem(TOKEN_KEY, t),
  clear: () => sessionStorage.removeItem(TOKEN_KEY),
};

export class ApiError extends Error {
  constructor(public status: number, message: string, public fieldErrors?: Record<string, string>) {
    super(message);
  }
}

let onUnauthorized: () => void = () => {};
export function setUnauthorizedHandler(fn: () => void) {
  onUnauthorized = fn;
}

async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  const headers: Record<string, string> = {};
  const token = tokenStore.get();
  if (token) headers.Authorization = `Bearer ${token}`;

  let payload: BodyInit | undefined;
  if (body instanceof FormData) {
    payload = body;
  } else if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
    payload = JSON.stringify(body);
  }

  let res: Response;
  try {
    res = await fetch(BASE + path, { method, headers, body: payload });
  } catch {
    throw new ApiError(0, 'Cannot reach the server. Check your connection and try again.');
  }

  if (res.status === 401 && token && !path.startsWith('/auth/')) {
    tokenStore.clear();
    onUnauthorized();
  }

  if (!res.ok) {
    const err = await res.json().catch(() => null);
    throw new ApiError(res.status, err?.message ?? `Request failed (${res.status})`, err?.errors);
  }
  if (res.status === 204) return undefined as T;
  return res.json() as Promise<T>;
}

function qs(params: Record<string, string | number | undefined | null>) {
  const s = new URLSearchParams();
  Object.entries(params).forEach(([k, v]) => {
    if (v !== undefined && v !== null && v !== '') s.set(k, String(v));
  });
  const str = s.toString();
  return str ? `?${str}` : '';
}

export interface ClaimQuery {
  status?: ClaimStatus | 'OPEN' | '';
  risk?: RiskLevel | '';
  q?: string;
  page?: number;
  size?: number;
  sort?: string;
  direction?: 'asc' | 'desc';
}

export const api = {
  auth: {
    login: (email: string, password: string) => request<AuthResponse>('POST', '/auth/login', { email, password }),
    register: (data: Record<string, string>) => request<AuthResponse>('POST', '/auth/register', data),
    me: () => request<User>('GET', '/auth/me'),
  },
  claims: {
    list: (q: ClaimQuery = {}) => request<Page<Claim>>('GET', '/claims' + qs({ ...q })),
    get: (id: number) => request<Claim>('GET', `/claims/${id}`),
    timeline: (id: number) => request<TimelineEvent[]>('GET', `/claims/${id}/timeline`),
    submit: (data: { policyId: number; description: string; claimAmount: number; incidentDate: string }) =>
      request<Claim>('POST', '/claims', data),
    startReview: (id: number) => request<Claim>('PUT', `/claims/${id}/start-review`),
    approve: (id: number, reviewNotes: string) => request<Claim>('PUT', `/claims/${id}/approve`, { reviewNotes }),
    reject: (id: number, reviewNotes: string) => request<Claim>('PUT', `/claims/${id}/reject`, { reviewNotes }),
    rescore: (id: number) => request<Claim>('POST', `/claims/${id}/recalculate-risk`),
    documents: (id: number) => request<ClaimDocument[]>('GET', `/claims/${id}/documents`),
    upload: (id: number, file: File) => {
      const fd = new FormData();
      fd.append('file', file);
      return request<ClaimDocument>('POST', `/claims/${id}/documents`, fd);
    },
  },
  policies: {
    list: () => request<Policy[]>('GET', '/policies'),
    create: (data: Record<string, unknown>) => request<Policy>('POST', '/policies', data),
    setStatus: (id: number, status: PolicyStatus) => request<Policy>('PUT', `/policies/${id}/status`, { status }),
  },
  customers: {
    list: () => request<Customer[]>('GET', '/customers'),
    me: () => request<Customer>('GET', '/customers/me'),
    update: (id: number, data: Record<string, string>) => request<Customer>('PUT', `/customers/${id}`, data),
  },
  stats: {
    staff: () => request<Stats>('GET', '/stats'),
    mine: () => request<CustomerStats>('GET', '/stats/me'),
  },
  admin: {
    users: () => request<User[]>('GET', '/admin/users'),
    createUser: (data: { fullName: string; email: string; password: string; role: Role }) =>
      request<User>('POST', '/admin/users', data),
    setEnabled: (id: number, enabled: boolean) => request<User>('PUT', `/admin/users/${id}/status`, { enabled }),
    unlock: (id: number) => request<User>('POST', `/admin/users/${id}/unlock`),
    createCustomerLogin: (customerId: number, temporaryPassword: string) =>
      request<User>('POST', `/admin/customers/${customerId}/login`, { temporaryPassword }),
    audit: (q: { action?: string; actor?: string; page?: number; size?: number }) =>
      request<Page<AuditLog>>('GET', '/admin/audit-logs' + qs(q)),
  },
};

/**
 * Downloads go through fetch (so the token is sent) and are saved as a file.
 * The browser never opens them inline.
 */
export async function downloadDocument(doc: ClaimDocument) {
  const res = await fetch(`${BASE}/claims/documents/${doc.id}/download`, {
    headers: { Authorization: `Bearer ${tokenStore.get() ?? ''}` },
  });
  if (!res.ok) throw new ApiError(res.status, 'Could not download this file');
  const url = URL.createObjectURL(await res.blob());
  const a = document.createElement('a');
  a.href = url;
  a.download = doc.fileName;
  a.click();
  URL.revokeObjectURL(url);
}
