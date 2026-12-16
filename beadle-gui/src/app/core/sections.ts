import {UserRole} from './models';

export interface AppSection {
  path: string;
  label: string;
  heading: string;
  description?: string;
  allowedFor: UserRole[]
}

export interface AppTab {
  path: string;
  label: string;
}

export const CHANGES: AppSection = {
  path: '/changes',
  label: 'Changes',
  heading: 'Changes',
  allowedFor: ['BEADLE_AUDIT', 'BEADLE_ADMIN', 'BEADLE_USER']
};

export const NEW_CHANGE: AppSection = {
  path: '/new-change',
  label: 'New Change',
  heading: 'New Change',
  description:
    "Create a new change in guided steps. Some fields are pre-filled based on the selected product template. Review default values, adjust anything if needed, and complete any missing fields.",
  allowedFor: ['BEADLE_ADMIN', 'BEADLE_USER']
};

export const ADMIN: AppSection = {
  path: '/admin',
  label: 'Admin',
  heading: 'Beadle Admin',
  allowedFor: ['BEADLE_ADMIN']
};

export const ACTION_HISTORY: AppSection = {
  path: '/action-history',
  label: 'Action History',
  heading: 'Action History',
  allowedFor: ['BEADLE_ADMIN', 'BEADLE_AUDIT']
};

export const SECTIONS: readonly AppSection[] = [CHANGES, NEW_CHANGE, ADMIN, ACTION_HISTORY];

export const ADMIN_BUSINESS_SERVICES: AppTab = {
  path: '/admin/business-services',
  label: 'Business services',
};
export const ADMIN_PRODUCTS: AppTab = { path: '/admin/products', label: 'Product templates' };

export const ADMIN_TABS: readonly AppTab[] = [ADMIN_BUSINESS_SERVICES, ADMIN_PRODUCTS];

export function productPath(id: number | string): (string | number)[] {
  return [ADMIN_PRODUCTS.path, id];
}

export function changePath(id: number | string, ...rest: string[]): (string | number)[] {
  return [CHANGES.path, id, ...rest];
}
