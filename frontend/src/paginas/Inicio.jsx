import Boton from '../componentes/ui/Boton.jsx';
import Logo from '../componentes/layout/Logo.jsx';

// Página de inicio provisional: la landing completa (diseño de agencia) llega en el paso 10.
export default function Inicio() {
  return (
    <main className="mx-auto flex min-h-dvh max-w-3xl flex-col items-center justify-center gap-6 px-6 text-center">
      <Logo />
      <h1 className="text-5xl">Rescatamos alimentos. Generamos oportunidades.</h1>
      <p className="text-xl text-suave">Excedentes ricos a buen precio, cerca de ti.</p>
      <div className="flex gap-3">
        <Boton to="/explorar" tamano="lg">Explorar productos</Boton>
        <Boton to="/registro" variante="borde" tamano="lg">Crear cuenta</Boton>
      </div>
    </main>
  );
}
