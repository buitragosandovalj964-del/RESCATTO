/**
 * Colores de los gráficos de RESCATTO. Se validaron con el script de la skill `dataviz`
 * (modo claro, superficie blanca): 5/5 chequeos en verde: banda de luminosidad, croma,
 * separación para daltonismo (peor par adyacente ΔE 19,2), piso de visión normal (20,8) y contraste ≥ 3:1.
 *
 * El color sigue a la ENTIDAD, no a su posición: "recogidas" es siempre verde en todos los gráficos.
 * Y nunca es lo único que identifica algo: cada color va con una etiqueta de texto.
 */
export const COLORES_GRAFICO = {
  recogidas: '#2f8a63',
  sinVender: '#4a6fd0',
  noRecogidas: '#e07a2f',
  // Elementos de apoyo (recesivos)
  cuadricula: '#eadfc9',
  ejes: '#566a60',
  superficie: '#ffffff',
};

/** Orden fijo de las categorías del desglose de unidades (nunca se reordena ni se cicla). */
export const RESULTADOS_UNIDADES = [
  { clave: 'recogidas', etiqueta: 'Recogidas', color: COLORES_GRAFICO.recogidas },
  { clave: 'sinVender', etiqueta: 'Sin vender', color: COLORES_GRAFICO.sinVender },
  { clave: 'noRecogidas', etiqueta: 'No recogidas', color: COLORES_GRAFICO.noRecogidas },
];
