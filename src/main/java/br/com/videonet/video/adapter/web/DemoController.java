package br.com.videonet.video.adapter.web;

import io.swagger.v3.oas.annotations.Hidden;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Configuração lida pela página da demonstração ({@code /index.html}). */
@Hidden
@RestController
public class DemoController {

  private final String authUrl;

  public DemoController(@Value("${videonet.demo.auth-url}") String authUrl) {
    this.authUrl = authUrl;
  }

  @GetMapping("/demo/config")
  public Map<String, String> config() {
    return Map.of("authUrl", authUrl);
  }
}
