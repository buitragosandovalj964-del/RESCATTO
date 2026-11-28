import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { authApi } from '../api/authApi.js';
import { definirManejadorDeSesionExpirada } from '../api/apiClient.js';

const AuthContext = createContext(null);

/**
 * Estado de sesión de la app. `estado`: 'cargando' (intentando restaurar), 'autenticado' o 'anonimo'.
 * El rol que se guarda aquí solo sirve para ocultar o mostrar botones; la seguridad real está en el backend.
 */
export function AuthProvider({ children }) {
  const [usuario, setUsuario] = useState(null);
  const [estado, setEstado] = useState('cargando');

  useEffect(() => {
    // Si la renovación falla en cualquier momento, la app vuelve a "anónimo".
    definirManejadorDeSesionExpirada(() => {
      setUsuario(null);
      setEstado('anonimo');
    });

    // En StrictMode (desarrollo) este efecto corre dos veces; el vuelo único hace que ambas
    // ejecuciones compartan UN solo refresh y no se lea como reutilización del token.
    let activo = true;
    authApi.restaurarSesion().then((usuarioRestaurado) => {
      if (!activo) return;
      setUsuario(usuarioRestaurado);
      setEstado(usuarioRestaurado ? 'autenticado' : 'anonimo');
    });
    return () => {
      activo = false;
    };
  }, []);

  const iniciarSesion = useCallback(async (correo, contrasena) => {
    const usuarioAutenticado = await authApi.iniciarSesion(correo, contrasena);
    setUsuario(usuarioAutenticado);
    setEstado('autenticado');
    return usuarioAutenticado;
  }, []);

  const registrar = useCallback(async (datos) => {
    const usuarioNuevo = await authApi.registrar(datos);
    setUsuario(usuarioNuevo);
    setEstado('autenticado');
    return usuarioNuevo;
  }, []);

  const cerrarSesion = useCallback(async () => {
    await authApi.cerrarSesion();
    setUsuario(null);
    setEstado('anonimo');
  }, []);

  /** Reemplaza al usuario en memoria (p. ej. después de editar el perfil). */
  const actualizarUsuario = useCallback((usuarioActualizado) => setUsuario(usuarioActualizado), []);

  const valor = useMemo(
    () => ({ usuario, estado, iniciarSesion, registrar, cerrarSesion, actualizarUsuario }),
    [usuario, estado, iniciarSesion, registrar, cerrarSesion, actualizarUsuario],
  );

  return <AuthContext.Provider value={valor}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const contexto = useContext(AuthContext);
  if (!contexto) {
    throw new Error('useAuth debe usarse dentro de <AuthProvider>');
  }
  return contexto;
}
