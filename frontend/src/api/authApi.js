import { clienteApi } from './apiClient.js';

// Pista (no secreta) de que en este navegador hubo una sesión. La cookie de refresh es HttpOnly y
// JavaScript no puede verla; sin esta pista, todo visitante anónimo dispararía un 401 al cargar.
const CLAVE_PISTA = 'rescatto_sesion';
const guardarPista = () => { try { localStorage.setItem(CLAVE_PISTA, '1'); } catch { /* sin almacenamiento */ } };
const borrarPista = () => { try { localStorage.removeItem(CLAVE_PISTA); } catch { /* sin almacenamiento */ } };
const hayPista = () => { try { return localStorage.getItem(CLAVE_PISTA) === '1'; } catch { return true; } };

/** Llamadas HTTP de autenticación. Solo habla con la API; no conoce React. */
export const authApi = {
  async registrar(datos) {
    const { data } = await clienteApi.http.post('/auth/register', datos);
    clienteApi.guardarSesion(data);
    guardarPista();
    return data.user;
  },

  async iniciarSesion(correo, contrasena) {
    const { data } = await clienteApi.http.post('/auth/login', { email: correo, password: contrasena });
    clienteApi.guardarSesion(data);
    guardarPista();
    return data.user;
  },

  /** Recupera la sesión desde la cookie de refresh (al cargar la página). Devuelve null si no hay. */
  async restaurarSesion() {
    if (!hayPista()) return null; // nunca inició sesión aquí: no hay nada que restaurar
    try {
      const data = await clienteApi.renovarSesion();
      guardarPista();
      return data.user;
    } catch {
      clienteApi.limpiarSesion();
      borrarPista();
      return null;
    }
  },

  async cerrarSesion() {
    try {
      await clienteApi.http.post('/auth/logout');
    } finally {
      clienteApi.limpiarSesion();
      borrarPista();
    }
  },

  async obtenerPerfil() {
    const { data } = await clienteApi.http.get('/users/me');
    return data;
  },
};
