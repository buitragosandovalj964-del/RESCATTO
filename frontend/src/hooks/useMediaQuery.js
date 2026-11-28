import { useEffect, useState } from 'react';

/** ¿Se cumple la media query? Se actualiza si cambia el tamaño de la ventana. */
export function useMediaQuery(consulta) {
  const [coincide, setCoincide] = useState(() => window.matchMedia(consulta).matches);
  useEffect(() => {
    const lista = window.matchMedia(consulta);
    const alCambiar = (evento) => setCoincide(evento.matches);
    lista.addEventListener('change', alCambiar);
    setCoincide(lista.matches);
    return () => lista.removeEventListener('change', alCambiar);
  }, [consulta]);
  return coincide;
}
