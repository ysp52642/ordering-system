export interface OptionChoice {
  choiceId: string;
  name: string;
  priceDelta: number;
}

export type OptionGroupType = 'SINGLE' | 'MULTIPLE';

export interface OptionGroup {
  groupId: string;
  name: string;
  type: OptionGroupType;
  required: boolean;
  choices: OptionChoice[];
}

export interface MenuCategory {
  id: number;
  name: string;
  sortOrder: number;
  active: boolean;
  createdAt: string;
}

export interface MenuItem {
  id: number;
  categoryId: number;
  categoryName: string;
  name: string;
  description: string | null;
  basePrice: number;
  imageUrl: string | null;
  optionsSchema: OptionGroup[];
  available: boolean;
  sortOrder: number;
  createdAt: string;
  updatedAt: string;
}

export interface PublicMenuResponse {
  categories: MenuCategory[];
  items: MenuItem[];
}

export interface MenuItemUpsertPayload {
  categoryId: number;
  name: string;
  description: string;
  basePrice: number;
  imageUrl: string;
  optionsSchema: OptionGroup[];
  available: boolean;
  sortOrder: number;
}
