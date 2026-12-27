package com.sgr.ai.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.sgr.ai.service.RateLimitingInterceptor;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final RateLimitingInterceptor rateLimitingInterceptor;
    private final AiSwitchCheck aiSwitch;

    public WebConfig(RateLimitingInterceptor rateLimitingInterceptor, AiSwitchCheck aiSwitch) {
        this.rateLimitingInterceptor = rateLimitingInterceptor;
        this.aiSwitch = aiSwitch;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(aiSwitch).addPathPatterns("/api/workflows/submit/**");
        registry.addInterceptor(rateLimitingInterceptor)
                .addPathPatterns("/api/workflows/submit/**"); // Starting a job costs money; asking how it is going does not
    }
}
