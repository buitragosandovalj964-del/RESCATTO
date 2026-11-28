import { CheckCircle2, Info, TriangleAlert } from 'lucide-react';
import { createContext, useCallback, useContext, useMemo, useState } from 'react';

const ToastContext = createContext(null);
const ICONOS = { exito: CheckCircle2, error: TriangleAlert, info: Info };
const COLORES = {
  exito: 'bg-bosque-900 text-white',
  error: 'bg-peligro text-white',
  info: 'bg-tinta text-white',
};

/** Avisos breves. La región es aria-live: los lectores de pantalla anuncian cada mensaje. */
export function ToastProvider({ children }) {
  const [avisos, setAvisos] = useState([]);

  const mostrar = useCallback((mensaje, tipo = 'info') => {
    const id = crypto.randomUUID();
    setAvisos((actuales) => [...actuales, { id, mensaje, tipo }]);
    setTimeout(() => setAvisos((actuales) => actuales.filter((aviso) => aviso.id !== id)), 4500);
  }, []);

  const valor = useMemo(
    () => ({
      exito: (mensaje) => mostrar(mensaje, 'exito'),
      error: (mensaje) => mostrar(mensaje, 'error'),
      info: (mensaje) => mostrar(mensaje, 'info'),
    }),
    [mostrar],
  );

  return (
    <ToastContext.Provider value={valor}>
      {children}
      <div
        aria-live="polite"
        className="pointer-events-none fixed inset-x-0 bottom-24 z-[60] flex flex-col items-center gap-2 px-4 lg:bottom-6"
      >
        {avisos.map(({ id, mensaje, tipo }) => {
          const Icono = ICONOS[tipo];
          return (
            <div
              key={id}
              className={`animar-aparecer pointer-events-auto flex max-w-md items-center gap-3 rounded-control px-4 py-3 text-sm font-bold shadow-elevada ${COLORES[tipo]}`}
            >
              <Icono className="size-5 shrink-0" aria-hidden="true" />
              {mensaje}
            </div>
          );
        })}
      </div>
    </ToastContext.Provider>
  );
}

export function useToast() {
  const contexto = useContext(ToastContext);
  if (!contexto) throw new Error('useToast debe usarse dentro de <ToastProvider>');
  return contexto;
}
