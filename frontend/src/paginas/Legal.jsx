const DOCUMENTOS = {
  terminos: {
    titulo: 'Términos de uso y responsabilidad',
    secciones: [
      ['Qué es RESCATTO', 'RESCATTO es una plataforma que conecta negocios con excedentes de alimentos y personas u organizaciones interesadas en aprovecharlos. RESCATTO actúa únicamente como intermediario tecnológico: no produce, almacena, transporta ni entrega los alimentos.'],
      ['Responsabilidad del negocio', 'Cada negocio es el único responsable de la calidad, inocuidad, estado de conservación, rotulado y cumplimiento de la normativa sanitaria aplicable de los productos que publica, así como de la exactitud de la información de alérgenos. RESCATTO no verifica ni garantiza que un alimento sea apto para el consumo.'],
      ['Responsabilidad de quien reserva', 'Antes de consumir un producto, revísalo. Si tienes alergias o restricciones alimentarias, consulta al negocio al recogerlo. La información de alérgenos es suministrada por el negocio y puede estar incompleta.'],
      ['Reservas y recogida', 'Una reserva se confirma de inmediato si hay unidades disponibles. Se recoge en el horario indicado presentando el código de recogida y el pago, si lo hay, se hace directamente al negocio. Puedes cancelar hasta cierto tiempo antes del inicio de la recogida. Si no recoges una reserva, se registra una inasistencia; al acumular 3 se restringe temporalmente la posibilidad de reservar (7 días), y un administrador puede levantar la restricción.'],
      ['Conducta', 'No se permite publicar contenido falso o engañoso, ni suplantar a otras personas o negocios. RESCATTO puede suspender cuentas y retirar publicaciones que incumplan estas reglas.'],
      ['Aviso sobre este documento', 'RESCATTO es un proyecto de demostración con negocios y datos ficticios. Este texto es un modelo informativo y no constituye asesoría legal; un servicio real requeriría revisión jurídica.'],
    ],
  },
  privacidad: {
    titulo: 'Política de tratamiento de datos personales',
    secciones: [
      ['Marco legal', 'El tratamiento de datos personales en RESCATTO se rige por la Ley 1581 de 2012 y sus decretos reglamentarios, de Colombia.'],
      ['Qué datos recogemos', 'Nombre, correo electrónico, teléfono (opcional), contraseña (almacenada solo como hash) y, si lo autorizas en tu navegador, tu ubicación aproximada para mostrarte productos cercanos. La ubicación se usa en tu dispositivo y en la consulta de búsqueda; no se almacena de forma asociada a tu cuenta.'],
      ['Para qué los usamos', 'Crear y mantener tu cuenta, gestionar reservas y recogidas, mostrar productos cercanos y generar estadísticas agregadas de impacto que no identifican a ninguna persona.'],
      ['Tus derechos', 'Puedes conocer, actualizar, rectificar y solicitar la supresión de tus datos, y revocar tu autorización, en los términos de la ley. Puedes editar tu perfil desde la aplicación.'],
      ['Consentimiento', 'Al registrarte aceptas este tratamiento. Guardamos la fecha en que lo aceptaste.'],
      ['Aviso sobre este documento', 'RESCATTO es un proyecto de demostración. Este texto es un modelo informativo y no constituye asesoría legal.'],
    ],
  },
};

export default function Legal({ tipo }) {
  const { titulo, secciones } = DOCUMENTOS[tipo];
  return (
    <article className="mx-auto max-w-3xl px-4 py-10 sm:px-6">
      <h1 className="text-4xl">{titulo}</h1>
      <div className="mt-8 space-y-7">
        {secciones.map(([encabezado, texto]) => (
          <section key={encabezado}>
            <h2 className="text-2xl">{encabezado}</h2>
            <p className="mt-2 text-lg leading-relaxed">{texto}</p>
          </section>
        ))}
      </div>
    </article>
  );
}
