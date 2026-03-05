import api from './client';
import type {
  LoginRequest,
  LoginResponse,
  ChangePasswordRequest,
  UserResponse,
  CreateManagerRequest,
  ProductResponse,
  ProductRequest,
  CategoryResponse,
  FactoryResponse,
  FactoryRequest,
  ProductionDataPoint,
  Country,
  City,
  Page,
} from '../types';

// ============ AUTH ============
export const authApi = {
  login: (data: LoginRequest) => api.post<LoginResponse>('/auth/login', data),
  changePassword: (data: ChangePasswordRequest) => api.post('/auth/change-password', data),
  me: () => api.get<LoginResponse>('/auth/me'),
};

// ============ MANAGERS ============
export const managerApi = {
  create: (data: CreateManagerRequest, profileImage?: File) => {
    const formData = new FormData();
    formData.append('data', new Blob([JSON.stringify(data)], { type: 'application/json' }));
    if (profileImage) formData.append('profileImage', profileImage);
    return api.post<UserResponse>('/managers', formData);
  },
  list: (params: { search?: string; page?: number; size?: number }) =>
    api.get<Page<UserResponse>>('/managers', { params }),
  block: (id: number) => api.patch(`/managers/${id}/block`),
  unblock: (id: number) => api.patch(`/managers/${id}/unblock`),
};

// ============ PRODUCTS ============
export const productApi = {
  create: (data: ProductRequest, image?: File) => {
    const formData = new FormData();
    formData.append('data', new Blob([JSON.stringify(data)], { type: 'application/json' }));
    if (image) formData.append('image', image);
    return api.post<ProductResponse>('/products', formData);
  },
  update: (id: number, data: ProductRequest, image?: File) => {
    const formData = new FormData();
    formData.append('data', new Blob([JSON.stringify(data)], { type: 'application/json' }));
    if (image) formData.append('image', image);
    return api.put<ProductResponse>(`/products/${id}`, formData);
  },
  get: (id: number) => api.get<ProductResponse>(`/products/${id}`),
  delete: (id: number) => api.delete(`/products/${id}`),
  search: (params: {
    search?: string; categoryId?: number; onSale?: boolean;
    minPrice?: number; maxPrice?: number;
    page?: number; size?: number; sortBy?: string; sortDir?: string;
  }) => api.get<Page<ProductResponse>>('/products', { params }),
  toggleSale: (id: number) => api.patch<ProductResponse>(`/products/${id}/toggle-sale`),
  getCategories: () => api.get<CategoryResponse[]>('/products/categories'),
  createCategory: (name: string, description: string) =>
    api.post<CategoryResponse>('/products/categories', { name, description }),
  deleteCategory: (id: number) => api.delete(`/products/categories/${id}`),
};

// ============ FACTORIES ============
export const factoryApi = {
  create: (data: FactoryRequest, images?: File[]) => {
    const formData = new FormData();
    formData.append('data', new Blob([JSON.stringify(data)], { type: 'application/json' }));
    if (images) images.forEach((img) => formData.append('images', img));
    return api.post<FactoryResponse>('/factories', formData);
  },
  update: (id: number, data: FactoryRequest, images?: File[]) => {
    const formData = new FormData();
    formData.append('data', new Blob([JSON.stringify(data)], { type: 'application/json' }));
    if (images) images.forEach((img) => formData.append('images', img));
    return api.put<FactoryResponse>(`/factories/${id}`, formData);
  },
  get: (id: number) => api.get<FactoryResponse>(`/factories/${id}`),
  delete: (id: number) => api.delete(`/factories/${id}`),
  search: (params: { search?: string; page?: number; size?: number }) =>
    api.get<Page<FactoryResponse>>('/factories', { params }),
  getProducts: (factoryId: number) =>
    api.get<ProductResponse[]>(`/factories/${factoryId}/products`),
  getProductionData: (factoryId: number, productId: number, params: {
    period?: string; from?: string; to?: string;
  }) =>
    api.get<ProductionDataPoint[]>(`/factories/${factoryId}/products/${productId}/production`, { params }),
};

// ============ LOCATIONS ============
export const locationApi = {
  getCountries: () => api.get<Country[]>('/countries'),
  getCities: (countryId: number) => api.get<City[]>(`/countries/${countryId}/cities`),
};
