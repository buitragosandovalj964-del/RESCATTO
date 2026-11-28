import { forwardRef, useId } from 'react';

/**
 * Campo de formulario accesible: etiqueta SIEMPRE visible y asociada (htmlFor), ayuda y error
 * enlazados con aria-describedby. El error se anuncia (role="alert") y no depende solo del color.
 */
const Campo = forwardRef(function Campo(
  { etiqueta, error, ayuda, tipo = 'text', className = '', componente = 'input', children, ...resto },
  ref,
) {
  const id = useId();
  const idAyuda = ayuda ? `${id}-ayuda` : undefined;
  const idError = error ? `${id}-error` : undefined;
  const Elemento = componente;

  return (
    <div className={className}>
      <label htmlFor={id} className="mb-1.5 block text-sm font-bold text-bosque-900">
        {etiqueta}
      </label>
      <Elemento
        id={id}
        ref={ref}
        type={componente === 'input' ? tipo : undefined}
        aria-invalid={error ? 'true' : undefined}
        aria-describedby={[idAyuda, idError].filter(Boolean).join(' ') || undefined}
        className={[
          'min-h-12 w-full rounded-control border-2 bg-white px-4 py-2.5 text-base text-tinta',
          'placeholder:text-suave/70 transition-colors duration-200',
          error ? 'border-peligro' : 'border-arena-200 hover:border-arena-300 focus:border-bosque-600',
        ].join(' ')}
        {...resto}
      >
        {children}
      </Elemento>
      {ayuda && !error && (
        <p id={idAyuda} className="mt-1.5 text-sm text-suave">
          {ayuda}
        </p>
      )}
      {error && (
        <p id={idError} role="alert" className="mt-1.5 text-sm font-semibold text-peligro">
          {error}
        </p>
      )}
    </div>
  );
});

export default Campo;
