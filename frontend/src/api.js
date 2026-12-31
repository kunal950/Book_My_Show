import axios from 'axios';

const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL || 'http://localhost:8080',
});

// Move the existing browser login into this tab once. New logins are independent per tab.
for (const key of ['token', 'user']) {
  const previous = localStorage.getItem(key);
  if (previous && !sessionStorage.getItem(key)) sessionStorage.setItem(key, previous);
  localStorage.removeItem(key);
}

// Attach the JWT to every request
api.interceptors.request.use((config) => {
  const token = sessionStorage.getItem('token');
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

export const errorMsg = (e) => e.response?.data?.error || e.message;

export const getUser = () => {
  try { return JSON.parse(sessionStorage.getItem('user')); } catch { return null; }
};

export default api;
