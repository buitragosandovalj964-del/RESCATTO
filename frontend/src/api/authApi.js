import { clienteApi } from './apiClient.js';

/** Llamadas HTTP de autenticación. Solo habla con la API; no conoce React. */
export const authApi = {
  async registrar(datos) {
    const { data } = await clienteApi.http.post('/auth/register', datos);
    clienteApi.guardarSesion(data);
    return data.user;
  },

  async iniciarSesion(correo, contrasena) {
    const { data } = await clienteApi.http.post('/auth/login', { email: correo, password: contrasena });
    clienteApi.guardarSesion(data);
    return data.user;
  },

  /** Recupera la sesión desde la cookie de refresh (al cargar la página). Devuelve null si no hay. */
  async restaurarSesion() {
    try {
      const data = await clienteApi.renovarSesion();
      return data.user;
    } catch {
      clienteApi.limpiarSesion();
      return null;
    }
  },

  async cerrarSesion() {
    try {
      await clienteApi.http.post('/auth/logout');
    } finally {
      clienteApi.limpiarSesion();
    }
  },

  async obtenerPerfil() {
    const { data } = await clienteApi.http.get('/users/me');
    return data;
  },
};
