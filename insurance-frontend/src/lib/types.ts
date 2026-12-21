// Mirrors the backend's response DTOs.

export type Role = 'CUSTOMER' | 'ADJUSTER' | 'ADMIN';
export type ClaimStatus = 'PENDING' | 'UNDER_REVIEW' | 'APPROVED' | 'REJECTED';
export type RiskLevel = 'LOW' | 'MEDIUM' | 'HIGH';
export type ScoringStatus = 'PENDING' | 'COMPLETED' | 'FAILED';
export type PolicyStatus = 'ACTIVE' | 'EXPIRED' | 'CANCELLED' | 'SUSPENDED';

export interface User {
  id: number;
  email: string;
  fullName: string;
  role: Role;
  customerId: number | null;
  enabled: boolean;
  locked: boolean;
  lastLoginAt: string | null;
  createdAt: string;
}

export interface AuthResponse {
  token: string;
  tokenType: string;
  expiresInSeconds: number;
  user: User;
}

export interface Customer {
  id: number;
  firstName: string;
  lastName: string;
  fullName: string;
  email: string;
  phone: string;
  address: string | null;
  createdAt: string;
  hasLogin: boolean | null;
}

export interface Policy {
  id: number;
  policyNumber: string;
  policyType: string;
  coverageAmount: number;
  premiumAmount: number;
  startDate: string;
  endDate: string;
  status: PolicyStatus;
  customerId: number;
  customerName: string;
  createdAt: string;
}

export interface AnomalyBreakdown {
  frequencyScore: number;
  amountPatternScore: number;
  timePatternScore: number;
  treatmentPatternScore: number;
  compositeAnomalyScore: number;
  priorClaimsCount: number | null;
  recentClaims30d: number | null;
  recentClaims90d: number | null;
  coverageRatio: number | null;
  historicalAverageAmount: number | null;
  daysSincePolicyStart: number | null;
  daysToPolicyExpiry: number | null;
  reportingLagDays: number | null;
  flags: string[];
}

export interface LlmDetails {
  llmScore: number;
  credibility: 'HIGH' | 'MODERATE' | 'SUSPICIOUS';
  sentimentAnalysis: string;
  semanticFlags: string[];
  evidenceSummary: string;
  modelUsed: string;
}

export interface Risk {
  scoringStatus: ScoringStatus;
  level: RiskLevel | null;
  score: number | null;
  recommendedAction: 'NORMAL' | 'REVIEW' | 'INVESTIGATION' | null;
  anomalyScore: number | null;
  llmScore: number | null;
  anomalyBreakdown: AnomalyBreakdown | null;
  llmEvidence: string | null;
  llmDetails: LlmDetails | null;
}

export interface Claim {
  id: number;
  description: string;
  claimAmount: number;
  incidentDate: string;
  status: ClaimStatus;
  reviewNotes: string | null;
  reviewedBy: string | null;
  reviewedAt: string | null;
  createdAt: string;
  updatedAt: string;
  policy: { id: number; policyNumber: string; policyType: string; coverageAmount: number } | null;
  customer: { id: number; name: string; email: string } | null;
  risk: Risk | null;
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface TimelineEvent {
  action: string;
  label: string;
  actor: string | null;
  actorRole: string | null;
  details: string | null;
  at: string;
}

export interface ClaimDocument {
  id: number;
  fileName: string;
  contentType: string;
  sizeBytes: number;
  sha256: string;
  uploadedBy: string;
  uploadedAt: string;
}

export interface Stats {
  totalClaims: number;
  pending: number;
  underReview: number;
  approved: number;
  rejected: number;
  highRisk: number;
  mediumRisk: number;
  lowRisk: number;
  scoringPending: number;
  totalClaimed: number;
  totalApproved: number;
  customers: number;
  activePolicies: number;
  monthly: { month: string; claims: number; amount: number; highRisk: number }[];
}

export interface CustomerStats {
  policies: number;
  activePolicies: number;
  claims: number;
  pending: number;
  approved: number;
  rejected: number;
}

export interface AuditLog {
  id: number;
  actor: string;
  actorRole: string | null;
  action: string;
  entityType: string | null;
  entityId: number | null;
  details: string | null;
  ipAddress: string | null;
  createdAt: string;
}
