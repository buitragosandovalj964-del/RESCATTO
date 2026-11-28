import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { notificacionesApi } from '../api/notificacionesApi.js';
import { useAuth } from '../auth/AuthContext.jsx';

const NotificacionesContext = createContext({ noLeidas: 0, refrescar: () => {} });
const INTERVALO_MS = 60_000;

/**
 * Contador de notificaciones sin leer. Se consulta cada minuto y al volver a la pestaña, y solo con sesión
 * iniciada y la pestaña visible (no gasta peticiones en segundo plano). No usa WebSockets a propósito: es
 * una demo gratuita y un sondeo liviano basta.
 */
export function NotificacionesProvider({ children }) {
  const { usuario } = useAuth();
  const [noLeidas, setNoLeidas] = useState(0);

  const refrescar = useCallback(() => {
    if (!usuario) return;
    notificacionesApi.contarNoLeidas().then(setNoLeidas).catch(() => {});
  }, [usuario]);

  useEffect(() => {
    if (!usuario) {
      setNoLeidas(0);
      return undefined;
    }
    refrescar();
    const temporizador = setInterval(() => {
      if (document.visibilityState === 'visible') refrescar();
    }, INTERVALO_MS);
    const alVolver = () => document.visibilityState === 'visible' && refrescar();
    document.addEventListener('visibilitychange', alVolver);
    return () => {
      clearInterval(temporizador);
      document.removeEventListener('visibilitychange', alVolver);
    };
  }, [usuario, refrescar]);

  const valor = useMemo(() => ({ noLeidas, refrescar }), [noLeidas, refrescar]);
  return <NotificacionesContext.Provider value={valor}>{children}</NotificacionesContext.Provider>;
}

export const useNotificaciones = () => useContext(NotificacionesContext);
