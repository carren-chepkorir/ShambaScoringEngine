package com.kokodev.credit.shamba.Tools;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

@Component
@Slf4j
public class WeatherTool {
    private final WebClient webClient;

    public WeatherTool(WebClient.Builder builder) {
        this.webClient = builder.baseUrl("https://api.open-meteo.com").build();
    }
}
