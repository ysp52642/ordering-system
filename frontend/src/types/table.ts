export type TableStatus = 'AVAILABLE' | 'OCCUPIED' | 'INACTIVE';

export interface DiningTable {
  id: number;
  tableCode: string;
  tableName: string;
  capacity: number;
  status: TableStatus;
  qrToken: string;
  createdAt: string;
  updatedAt: string;
}

export interface DiningTablePayload {
  tableCode: string;
  tableName: string;
  capacity: number;
  status: TableStatus;
}
