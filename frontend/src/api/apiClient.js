import axios from 'axios';

// Rutas de autenticación: un 401 aquí es una respuesta normal ("credenciales incorrectas",
// "sesión inválida"), NO un access token vencido, así que nunca disparan una renovación.
const RUTAS_DE_AUTENTICACION = /^\/auth\/(login|register|refresh|logout)/;

/**
 * Crea el cliente HTTP de la aplicación.
 *
 * - El access token vive SOLO en memoria (variable del cierre): no va a localStorage, así un XSS
 *   no puede robarlo para siempre y recargar la página lo pierde a propósito (se recupera con el refresh).
 * - El refresh token viaja en una cookie HttpOnly que JavaScript no puede leer.
 * - Renovación de VUELO ÚNICO: si varias peticiones reciben 401 a la vez, se hace UN solo refresh y
 *   todas esperan la misma promesa. El refresh rota en cada uso: dos refresh simultáneos con la misma
 *   cookie el backend los leería como robo y cerraría la sesión.
 *
 * Es una fábrica (y no un singleton) para poder probarla con un adaptador falso.
 */
export function crearClienteApi({ baseURL = '/api', adapter, alExpirarSesion = () => {} } = {}) {
  let tokenDeAcceso = null;
  let renovacionEnCurso = null;

  const opcionesBase = { baseURL, ...(adapter ? { adapter } : {}) };
  const http = axios.create(opcionesBase);
  // Cliente "limpio" (sin interceptores) para el refresh: evita bucles de renovación.
  const clienteSinInterceptores = axios.create(opcionesBase);

  const obtenerTokenDeAcceso = () => tokenDeAcceso;
  const guardarSesion = (respuestaDeAutenticacion) => {
    tokenDeAcceso = respuestaDeAutenticacion.accessToken;
  };
  const limpiarSesion = () => {
    tokenDeAcceso = null;
  };

  function renovarSesion() {
    if (!renovacionEnCurso) {
      renovacionEnCurso = clienteSinInterceptores
        .post('/auth/refresh')
        .then((respuesta) => {
          guardarSesion(respuesta.data);
          return respuesta.data;
        })
        .finally(() => {
          renovacionEnCurso = null;
        });
    }
    return renovacionEnCurso;
  }

  http.interceptors.request.use((config) => {
    if (tokenDeAcceso) {
      config.headers.Authorization = `Bearer ${tokenDeAcceso}`;
    }
    return config;
  });

  http.interceptors.response.use(
    (respuesta) => respuesta,
    async (error) => {
      const { config, response } = error;
      const esAccessTokenVencido =
        response?.status === 401 &&
        config &&
        !config._yaReintentada &&
        !RUTAS_DE_AUTENTICACION.test(config.url ?? '');

      if (!esAccessTokenVencido) {
        return Promise.reject(error);
      }

      config._yaReintentada = true; // un solo reintento por petición: sin bucles
      try {
        const sesion = await renovarSesion();
        config.headers.Authorization = `Bearer ${sesion.accessToken}`;
        return http(config);
      } catch (errorDeRenovacion) {
        limpiarSesion();
        alExpirarSesion();
        return Promise.reject(error);
      }
    },
  );

  return { http, renovarSesion, obtenerTokenDeAcceso, guardarSesion, limpiarSesion };
}

// Instancia que usa la aplicación. alExpirarSesion lo conecta AuthContext al montarse.
let manejadorDeSesionExpirada = () => {};
export const definirManejadorDeSesionExpirada = (manejador) => {
  manejadorDeSesionExpirada = manejador;
};

export const clienteApi = crearClienteApi({
  alExpirarSesion: () => manejadorDeSesionExpirada(),
});
