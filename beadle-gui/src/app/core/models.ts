export interface FieldProblem {
  field: string;
  message: string;
}

export interface BusinessService {
  id: number;
  name: string;
  version: number;
  productCount: number;
  changeCount: number;
}

export interface BusinessServiceRequest {
  name: string;
  version: number | null;
}

export interface LookupItem {
  value: string;
  detail: string | null;
}

export type LookupKind =
  | 'users'
  | 'business-services'
  | 'assignment-groups'
  | 'releases'
  | 'configuration-items'
  | 'incidents'
  | 'problems'
  | 'clients'
  | 'ai-generated-code';

export type UserRole =
  | 'BEADLE_AUDIT'
  | 'BEADLE_ADMIN'
  | 'BEADLE_USER'

export interface SignedInUser {
  name: string;
  email: string | null;
  roles: UserRole[]
}

/** What Beadle answers to signing out with Ping: where the browser ends its session at Ping too. */
export interface SignedOut {
  redirectUrl: string;
}

export interface Product {
  id: number;
  name: string;
  ownerTeam: string | null;
  contactEmail: string | null;
  businessServiceId: number | null;
  businessServiceName: string | null;
  version: number;
  updatedAt: string;
}

export interface ProductRequest {
  name: string;
  businessServiceId: number | null;
  ownerTeam: string | null;
  contactEmail: string | null;
  version: number | null;
}
