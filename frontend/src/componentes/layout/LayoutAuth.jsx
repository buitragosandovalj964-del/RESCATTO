import Logo from './Logo.jsx';

/** Marco de las pantallas de ingreso y registro: foto y mensaje de marca a la izquierda (escritorio). */
export default function LayoutAuth({ titulo, subtitulo, children }) {
  return (
    <div className="grid min-h-dvh lg:grid-cols-[minmax(0,5fr)_minmax(0,6fr)]">
      <aside className="relative hidden overflow-hidden bg-bosque-900 lg:block">
        <img src="/demo/pan-artesanal.jpg" alt="" className="absolute inset-0 size-full object-cover opacity-40" />
        <div className="absolute inset-0 bg-gradient-to-t from-bosque-950 via-bosque-900/60 to-bosque-900/30" />
        <div className="relative flex h-full flex-col justify-between p-10 text-crema">
          <Logo claro />
          <div>
            <p className="font-display text-4xl font-semibold leading-tight">
              Rescatamos alimentos.
              <br />
              Generamos oportunidades.
            </p>
            <p className="mt-4 max-w-sm text-lg text-hoja-200">
              Productos ricos a buen precio cerca de ti, y menos comida a la basura.
            </p>
          </div>
        </div>
      </aside>

      <main className="flex flex-col px-5 py-6 sm:px-10">
        <div className="lg:hidden">
          <Logo />
        </div>
        <div className="mx-auto flex w-full max-w-md flex-1 flex-col justify-center py-8">
          <h1 className="text-4xl">{titulo}</h1>
          {subtitulo && <p className="mt-2 text-lg text-suave">{subtitulo}</p>}
          <div className="mt-8">{children}</div>
        </div>
      </main>
    </div>
  );
}
