export interface LoginRequest {
  username: string;
  password: string;
}

export interface LoginResponse {
  token: string;
  username: string;
  role: string;
  mustChangePassword: boolean;
  userId: number;
  firstName: string;
  lastName: string;
  profileImagePath: string | null;
}

export interface ChangePasswordRequest {
  currentPassword: string;
  newPassword: string;
}

export interface UserResponse {
  id: number;
  username: string;
  firstName: string;
  lastName: string;
  email: string;
  role: string;
  profileImagePath: string | null;
  active: boolean;
  blocked: boolean;
  createdAt: string;
}

export interface CreateManagerRequest {
  username: string;
  firstName: string;
  lastName: string;
  email: string;
  password: string;
  confirmPassword: string;
}

export interface ProductRequest {
  name: string;
  description: string;
  price: number;
  weight: number;
  categoryId: number | null;
  onSale: boolean;
  factoryIds: number[];
}

export interface ProductResponse {
  id: number;
  name: string;
  description: string;
  price: number;
  weight: number;
  imagePath: string | null;
  onSale: boolean;
  categoryName: string | null;
  categoryId: number | null;
  factories: { id: number; name: string }[];
  createdAt: string;
  updatedAt: string;
}

export interface CategoryResponse {
  id: number;
  name: string;
  description: string;
}

export interface FactoryRequest {
  name: string;
  address: string;
  countryId: number;
  cityId: number;
  latitude: number;
  longitude: number;
}

export interface FactoryResponse {
  id: number;
  name: string;
  address: string;
  countryName: string;
  countryId: number;
  cityName: string;
  cityId: number;
  latitude: number;
  longitude: number;
  imagePaths: string[];
  online: boolean;
  lastHeartbeat: string | null;
  createdAt: string;
}

export interface ProductionDataPoint {
  timestamp: string;
  quantity: number;
}

export interface Country {
  id: number;
  name: string;
  code: string;
}

export interface City {
  id: number;
  name: string;
}

export interface Page<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}
