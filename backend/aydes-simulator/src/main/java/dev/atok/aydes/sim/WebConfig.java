package dev.atok.aydes.sim;

import dev.atok.aydes.sim.chaos.ServiceGateInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    static final String[] SERVICE_PATHS = {
        "/identity/**", "/organization/**", "/incident/**", "/gis/**", "/symbology/**", "/task/**",
        "/routing/**", "/inbox/**", "/sms/**"};

    private final ServiceGateInterceptor gate;

    public WebConfig(ServiceGateInterceptor gate) {
        this.gate = gate;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(gate).addPathPatterns(SERVICE_PATHS);
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/sim/**").allowedOriginPatterns("*").allowedMethods("*");
    }
}
