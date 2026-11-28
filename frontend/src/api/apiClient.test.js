import axios from 'axios';
import { describe, expect, it, vi } from 'vitest';
import { crearClienteApi } from './apiClient.js';

/** Respuesta 200 o 401 construida a mano, como lo haría el adaptador real de axios. */
function responder(config, status, data = {}) {
  const respuesta = { data, status, statusText: String(status), headers: {}, config };
  if (status >= 400) {
    return Promise.reject(
      new axios.AxiosError(`Error ${status}`, 'ERR_BAD_REQUEST', config, null, respuesta),
    );
  }
  return Promise.resolve(respuesta);
}

/**
 * Servidor falso. Una ruta protegida responde 401 salvo que la petición lleve el token vigente.
 * Cuenta cuántas veces se llamó al refresh y permite que este falle.
 */
function crearServidorFalso({ refreshFalla = false } = {}) {
  const estado = { llamadasARefresh: 0, tokenVigente: 'token-viejo', peticiones: [] };

  const adaptador = async (config) => {
    estado.peticiones.push(`${config.method} ${config.url}`);

    if (config.url === '/auth/refresh') {
      estado.llamadasARefresh += 1;
      await new Promise((resolver) => setTimeout(resolver, 20)); // da tiempo a que otras 401 lleguen
      if (refreshFalla) return responder(config, 401);
      estado.tokenVigente = `token-nuevo-${estado.llamadasARefresh}`;
      return responder(config, 200, { accessToken: estado.tokenVigente });
    }
    if (config.url === '/auth/login') return responder(config, 401); // credenciales incorrectas

    const autorizacion = config.headers.Authorization ?? config.headers.get?.('Authorization');
    return autorizacion === `Bearer ${estado.tokenVigente}`
      ? responder(config, 200, { ok: true })
      : responder(config, 401);
  };

  return { adaptador, estado };
}

describe('cliente API: renovación de sesión de vuelo único', () => {
  it('varios 401 simultáneos provocan UN solo refresh y todas las peticiones se reintentan', async () => {
    const { adaptador, estado } = crearServidorFalso();
    const cliente = crearClienteApi({ adapter: adaptador });
    cliente.guardarSesion({ accessToken: 'token-viejo-vencido' });

    const respuestas = await Promise.all([
      cliente.http.get('/reservations'),
      cliente.http.get('/listings'),
      cliente.http.get('/users/me'),
    ]);

    expect(estado.llamadasARefresh).toBe(1);
    expect(respuestas.map((respuesta) => respuesta.status)).toEqual([200, 200, 200]);
    expect(cliente.obtenerTokenDeAcceso()).toBe('token-nuevo-1');
  });

  it('si el refresh falla avisa una vez de la sesión expirada y rechaza las peticiones', async () => {
    const { adaptador, estado } = crearServidorFalso({ refreshFalla: true });
    const alExpirarSesion = vi.fn();
    const cliente = crearClienteApi({ adapter: adaptador, alExpirarSesion });
    cliente.guardarSesion({ accessToken: 'token-viejo-vencido' });

    const resultados = await Promise.allSettled([
      cliente.http.get('/reservations'),
      cliente.http.get('/listings'),
    ]);

    expect(estado.llamadasARefresh).toBe(1);
    expect(resultados.every((resultado) => resultado.status === 'rejected')).toBe(true);
    expect(alExpirarSesion).toHaveBeenCalled();
    expect(cliente.obtenerTokenDeAcceso()).toBeNull();
  });

  it('un 401 de /auth/login NO intenta renovar la sesión', async () => {
    const { adaptador, estado } = crearServidorFalso();
    const cliente = crearClienteApi({ adapter: adaptador });

    await expect(cliente.http.post('/auth/login', {})).rejects.toMatchObject({
      response: { status: 401 },
    });
    expect(estado.llamadasARefresh).toBe(0);
  });

  it('no entra en bucle: una petición se reintenta como máximo una vez', async () => {
    // El servidor rechaza siempre, aunque el token sea nuevo.
    const estado = { llamadasARefresh: 0, intentosAlRecurso: 0 };
    const adaptador = async (config) => {
      if (config.url === '/auth/refresh') {
        estado.llamadasARefresh += 1;
        return responder(config, 200, { accessToken: 'otro-token' });
      }
      estado.intentosAlRecurso += 1;
      return responder(config, 401);
    };
    const cliente = crearClienteApi({ adapter: adaptador });

    await expect(cliente.http.get('/recurso')).rejects.toMatchObject({ response: { status: 401 } });
    expect(estado.intentosAlRecurso).toBe(2); // el original + un reintento
    expect(estado.llamadasARefresh).toBe(1);
  });

  it('después de terminar una renovación, un 401 posterior vuelve a renovar', async () => {
    const { adaptador, estado } = crearServidorFalso();
    const cliente = crearClienteApi({ adapter: adaptador });
    cliente.guardarSesion({ accessToken: 'token-viejo-vencido' });

    await cliente.http.get('/reservations');
    expect(estado.llamadasARefresh).toBe(1);

    estado.tokenVigente = 'token-que-vencio-despues'; // el servidor invalida el token actual
    await cliente.http.get('/reservations');
    expect(estado.llamadasARefresh).toBe(2);
  });

  it('envía el access token en la cabecera Authorization', async () => {
    const { adaptador, estado } = crearServidorFalso();
    const cliente = crearClienteApi({ adapter: adaptador });
    cliente.guardarSesion({ accessToken: estado.tokenVigente });

    const respuesta = await cliente.http.get('/users/me');

    expect(respuesta.status).toBe(200);
    expect(estado.llamadasARefresh).toBe(0);
  });
});
