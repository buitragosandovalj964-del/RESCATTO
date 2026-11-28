import { X } from 'lucide-react';
import { useEffect, useId, useRef } from 'react';
import { createPortal } from 'react-dom';

const SELECTOR_FOCO =
  'a[href], button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])';

/**
 * Diálogo accesible: role="dialog" + aria-modal, foco atrapado dentro (Tab cicla), se cierra con Esc
 * o tocando el fondo, devuelve el foco al elemento que lo abrió y bloquea el scroll de la página.
 * En móvil se presenta como hoja inferior; en pantallas grandes, centrado.
 */
export default function Modal({ abierto, alCerrar, titulo, children, ancho = 'max-w-lg' }) {
  const idTitulo = useId();
  const contenedor = useRef(null);

  useEffect(() => {
    if (!abierto) return undefined;
    const elementoPrevio = document.activeElement;
    const overflowPrevio = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    contenedor.current?.querySelector(SELECTOR_FOCO)?.focus();

    const alTeclear = (evento) => {
      if (evento.key === 'Escape') {
        alCerrar();
        return;
      }
      if (evento.key !== 'Tab') return;
      const enfocables = [...contenedor.current.querySelectorAll(SELECTOR_FOCO)];
      if (enfocables.length === 0) return;
      const primero = enfocables[0];
      const ultimo = enfocables[enfocables.length - 1];
      if (evento.shiftKey && document.activeElement === primero) {
        evento.preventDefault();
        ultimo.focus();
      } else if (!evento.shiftKey && document.activeElement === ultimo) {
        evento.preventDefault();
        primero.focus();
      }
    };
    document.addEventListener('keydown', alTeclear);
    return () => {
      document.removeEventListener('keydown', alTeclear);
      document.body.style.overflow = overflowPrevio;
      elementoPrevio?.focus?.();
    };
  }, [abierto, alCerrar]);

  if (!abierto) return null;

  return createPortal(
    <div className="fixed inset-0 z-50 flex items-end justify-center sm:items-center">
      <div className="absolute inset-0 bg-bosque-950/60" onClick={alCerrar} aria-hidden="true" />
      <div
        ref={contenedor}
        role="dialog"
        aria-modal="true"
        aria-labelledby={idTitulo}
        className={`relative max-h-[92dvh] w-full ${ancho} overflow-y-auto rounded-t-3xl bg-crema p-5 shadow-elevada sm:rounded-3xl sm:p-7`}
        style={{ animation: 'subir-hoja 0.25s ease-out both' }}
      >
        <div className="mb-4 flex items-start justify-between gap-4">
          <h2 id={idTitulo} className="text-2xl">
            {titulo}
          </h2>
          <button
            type="button"
            onClick={alCerrar}
            aria-label="Cerrar"
            className="-mr-2 -mt-1 grid size-11 shrink-0 place-items-center rounded-full text-suave transition-colors hover:bg-arena-100"
          >
            <X className="size-6" aria-hidden="true" />
          </button>
        </div>
        {children}
      </div>
    </div>,
    document.body,
  );
}
