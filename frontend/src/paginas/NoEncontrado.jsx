import { Compass } from 'lucide-react';
import Boton from '../componentes/ui/Boton.jsx';
import EstadoVacio from '../componentes/ui/EstadoVacio.jsx';

export default function NoEncontrado() {
  return (
    <EstadoVacio
      icono={Compass}
      titulo="Esta página no existe"
      texto="Quizá el enlace cambió o se escribió mal. Volvamos a lo que importa: rescatar comida rica."
      accion={<Boton to="/explorar">Explorar productos</Boton>}
    />
  );
}
