package com.rescatto.common.web;

import java.io.IOException;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/**
 * Sirve el frontend compilado (carpeta classpath:/static) desde el mismo proceso que la API.
 * Así web y API comparten origen: no hace falta CORS y la cookie SameSite=Strict del refresh token funciona.
 *
 * <p>Fallback de React Router: una ruta de la interfaz (p. ej. /explorar o /negocio/reservas) que no es un archivo
 * real devuelve index.html para que el navegador la resuelva. Las rutas de la API y de documentación NO caen
 * aquí: un /api/inexistente sigue siendo un 404, no una página HTML.
 */
@Configuration
public class SpaWebConfig implements WebMvcConfigurer {

    private static final String[] NOT_SPA_PREFIXES = {"api/", "actuator", "v3/api-docs", "swagger-ui"};

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/")
                .resourceChain(true)
                .addResolver(new PathResourceResolver() {
                    @Override
                    protected Resource getResource(String resourcePath, Resource location) throws IOException {
                        Resource requested = location.createRelative(resourcePath);
                        if (requested.exists() && requested.isReadable()) {
                            return requested;
                        }
                        for (String prefix : NOT_SPA_PREFIXES) {
                            if (resourcePath.startsWith(prefix)) {
                                return null;
                            }
                        }
                        Resource index = new ClassPathResource("/static/index.html");
                        return index.exists() ? index : null;
                    }
                });
    }
}
