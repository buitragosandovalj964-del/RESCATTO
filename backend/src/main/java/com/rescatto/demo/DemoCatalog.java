package com.rescatto.demo;

import com.rescatto.business.BusinessType;
import java.util.List;

/** Datos FICTICIOS de la demostración: negocios en barrios reales de Bucaramanga y su área, y sus productos. */
final class DemoCatalog {

    static final String DOMAIN = "@demo.rescatto.app";
    static final String PASSWORD = "Demo1234";

    private DemoCatalog() {
    }

    record Product(String name, String description, int categoryId, String photo, int originalPrice, int price,
            String allergens) {
    }

    record DemoBusiness(String email, String ownerName, String name, BusinessType type, String address,
            String neighborhood, String city, double latitude, double longitude, boolean verified, String photo,
            List<Product> products) {
    }

    static final List<DemoBusiness> BUSINESSES = List.of(
            new DemoBusiness("negocio" + DOMAIN, "Laura Espinel", "Panadería La Espiga (demo)", BusinessType.BAKERY,
                    "Calle 48 # 33-20", "Cabecera", "Bucaramanga", 7.1135, -73.1102, true, "/demo/panaderia-vitrina.jpg",
                    List.of(new Product("Bolsa sorpresa de panes del día", "Surtido de panes artesanales horneados hoy.", 1,
                                    "/demo/pan-artesanal.jpg", 18000, 6000, "Gluten; puede contener trazas de semillas."),
                            new Product("Croissants de mantequilla (6 u.)", "Croissants del día, crujientes por fuera.", 1,
                                    "/demo/croissants.jpg", 21000, 9500, "Gluten, lácteos y huevo."))),
            new DemoBusiness("tinto" + DOMAIN, "Mateo Ríos", "Café El Tinto (demo)", BusinessType.CAFE,
                    "Carrera 27 # 42-10", "San Francisco", "Bucaramanga", 7.1219, -73.1176, true, "/demo/croissants.jpg",
                    List.of(new Product("Combo desayuno: croissant y jugo", "Croissant con jugo natural de naranja.", 1,
                                    "/demo/croissants.jpg", 14000, 7000, "Gluten, lácteos."),
                            new Product("Donas glaseadas (3 u.)", "Donas con chispas de colores.", 2,
                                    "/demo/donas.jpg", 12000, 5500, "Gluten, huevo, lácteos."))),
            new DemoBusiness("marco" + DOMAIN, "Marco Villamizar", "Pizzería Don Marco (demo)", BusinessType.RESTAURANT,
                    "Calle 30 # 10-15", "Cañaveral", "Floridablanca", 7.0867, -73.1085, true, "/demo/pizza.jpg",
                    List.of(new Product("Pizza personal de pollo y piña", "Porción grande recién horneada.", 3,
                                    "/demo/pizza.jpg", 16000, 8000, "Gluten y lácteos."),
                            new Product("Porciones de pizza para donación", "Para organizaciones sociales.", 3,
                                    "/demo/pizza.jpg", 0, 0, "Gluten y lácteos."))),
            new DemoBusiness("verde" + DOMAIN, "Sofía Cárdenas", "Frutería Verde Vivo (demo)", BusinessType.FRUIT_SHOP,
                    "Carrera 8 # 5-30", "Centro", "Floridablanca", 7.0622, -73.0865, true, "/demo/ensalada.jpg",
                    List.of(new Product("Ensalada fresca con jugo de naranja", "Lechuga, zanahoria, queso y nueces.", 4,
                                    "/demo/ensalada.jpg", 15000, 7500, "Frutos secos (nueces) y lácteos."),
                            new Product("Bowl de tofu, maíz y vegetales", "Bowl vegetariano del día.", 4,
                                    "/demo/bowl-ensalada.jpg", 17000, 8500, "Soya."))),
            new DemoBusiness("burger" + DOMAIN, "Andrés Pinto", "Burger Barrio (demo)", BusinessType.RESTAURANT,
                    "Calle 12 # 20-05", "Centro", "Girón", 7.0683, -73.1697, true, "/demo/hamburguesa.jpg",
                    List.of(new Product("Hamburguesa doble con queso", "Doble carne, queso, tomate y lechuga.", 3,
                            "/demo/hamburguesa.jpg", 24000, 12000, "Gluten, lácteos, huevo y mostaza."))),
            new DemoBusiness("horno" + DOMAIN, "Doña Rosa Álvarez", "Horno de Leña Piedecuesta (demo)", BusinessType.BAKERY,
                    "Carrera 7 # 9-40", "Centro", "Piedecuesta", 6.9877, -73.0502, true, "/demo/pan-artesanal.jpg",
                    List.of(new Product("Pan campesino y almojábanas", "Horneado en horno de leña esta mañana.", 1,
                            "/demo/pan-artesanal.jpg", 12000, 5000, "Gluten, lácteos."))),
            new DemoBusiness("dulce" + DOMAIN, "Valentina Ortiz", "Dulce Nube Pastelería (demo)", BusinessType.BAKERY,
                    "Carrera 33 # 52-18", "Cabecera", "Bucaramanga", 7.1098, -73.1075, true, "/demo/pastel-frambuesa.jpg",
                    List.of(new Product("Porción de pastel de frambuesa", "Pastel de pistacho con frambuesas.", 2,
                                    "/demo/pastel-frambuesa.jpg", 11000, 5500, "Gluten, lácteos, huevo y pistacho."),
                            new Product("Cupcakes de fresa (4 u.)", "Cupcakes con crema y fresa.", 2,
                                    "/demo/cupcakes.jpg", 16000, 8000, "Gluten, lácteos y huevo."))),
            // Sin verificar: aparece en la cola del admin para mostrar el flujo de verificación.
            new DemoBusiness("polo" + DOMAIN, "Camilo Reyes", "Heladería Polo Norte (demo)", BusinessType.OTHER,
                    "Calle 36 # 27-05", "Centro", "Bucaramanga", 7.1190, -73.1230, false, "/demo/cupcakes.jpg", List.of()));

    static final List<String> CLIENT_NAMES = List.of("Camila Rojas", "Julián Mantilla", "Daniela Prada", "Santiago Cáceres",
            "Mariana Arenas", "Felipe Gómez", "Isabela Duarte", "Nicolás Barrera", "Paula Jaimes", "Sebastián Ortega");
}
