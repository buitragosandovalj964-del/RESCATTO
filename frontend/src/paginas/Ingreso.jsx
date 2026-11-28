import { Sparkles } from 'lucide-react';
import { useState } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';
import { CUENTAS_DEMO, MOSTRAR_CUENTAS_DEMO } from '../auth/cuentasDemo.js';
import { destinoPorRol } from '../auth/RutaProtegida.jsx';
import LayoutAuth from '../componentes/layout/LayoutAuth.jsx';
import Boton from '../componentes/ui/Boton.jsx';
import Campo from '../componentes/ui/Campo.jsx';
import { mensajeDeError } from '../hooks/useConsulta.js';

export default function Ingreso() {
  const { usuario, iniciarSesion } = useAuth();
  const navegar = useNavigate();
  const ubicacion = useLocation();
  const [correo, setCorreo] = useState('');
  const [contrasena, setContrasena] = useState('');
  const [error, setError] = useState('');
  const [cargando, setCargando] = useState(false);

  if (usuario) return <Navigate to={ubicacion.state?.desde ?? destinoPorRol(usuario)} replace />;

  const entrar = async (correoIngresado, contrasenaIngresada) => {
    setError('');
    setCargando(true);
    try {
      const autenticado = await iniciarSesion(correoIngresado, contrasenaIngresada);
      navegar(ubicacion.state?.desde ?? destinoPorRol(autenticado), { replace: true });
    } catch (fallo) {
      setError(mensajeDeError(fallo, 'No pudimos iniciar sesión.'));
      setCargando(false);
    }
  };

  const alEnviar = (evento) => {
    evento.preventDefault();
    entrar(correo.trim(), contrasena);
  };

  return (
    <LayoutAuth titulo="Qué bueno verte de nuevo" subtitulo="Ingresa para reservar y gestionar tus recogidas.">
      <form onSubmit={alEnviar} className="space-y-5" noValidate>
        <Campo
          etiqueta="Correo electrónico"
          tipo="email"
          autoComplete="email"
          inputMode="email"
          value={correo}
          onChange={(evento) => setCorreo(evento.target.value)}
          required
        />
        <Campo
          etiqueta="Contraseña"
          tipo="password"
          autoComplete="current-password"
          value={contrasena}
          onChange={(evento) => setContrasena(evento.target.value)}
          required
        />
        {error && (
          <p role="alert" className="rounded-control bg-peligro-suave px-4 py-3 text-sm font-bold text-peligro">
            {error}
          </p>
        )}
        <Boton type="submit" tamano="lg" className="w-full" cargando={cargando} disabled={!correo || !contrasena}>
          Ingresar
        </Boton>
      </form>

      {MOSTRAR_CUENTAS_DEMO && (
        <section className="mt-8 rounded-tarjeta bg-hoja-50 p-4" aria-label="Acceso rápido de demostración">
          <p className="flex items-center gap-2 text-sm font-extrabold text-bosque-800">
            <Sparkles className="size-4" aria-hidden="true" /> Prueba la demo en un toque
          </p>
          <div className="mt-3 flex flex-wrap gap-2">
            {CUENTAS_DEMO.map(({ rol, correo: correoDemo, contrasena: contrasenaDemo }) => (
              <button
                key={rol}
                type="button"
                disabled={cargando}
                onClick={() => entrar(correoDemo, contrasenaDemo)}
                className="min-h-11 rounded-full border-2 border-bosque-700 bg-white px-5 text-sm font-extrabold text-bosque-800 transition-colors hover:bg-bosque-700 hover:text-white disabled:opacity-60"
              >
                Entrar como {rol}
              </button>
            ))}
          </div>
          <p className="mt-3 text-xs text-suave">Cuentas ficticias con datos de ejemplo.</p>
        </section>
      )}

      <p className="mt-8 text-center text-suave">
        ¿Aún no tienes cuenta?{' '}
        <Link to="/registro" className="font-extrabold text-bosque-700 underline underline-offset-4">
          Crea una gratis
        </Link>
      </p>
    </LayoutAuth>
  );
}
