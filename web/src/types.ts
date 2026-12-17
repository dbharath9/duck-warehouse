export const COLORS = ['Red', 'Green', 'Yellow', 'Black'] as const;
export const SIZES = ['XLarge', 'Large', 'Medium', 'Small', 'XSmall'] as const;

export type Color = (typeof COLORS)[number];
export type Size = (typeof SIZES)[number];
export type SortOrder = 'asc' | 'desc';

export interface Duck {
  id: number;
  color: Color;
  size: Size;
  price: number;
  quantity: number;
  version: number;
}

export interface NewDuck {
  color: Color;
  size: Size;
  price: number;
  quantity: number;
}

export interface DuckChanges {
  price: number;
  quantity: number;
  version: number;
}
