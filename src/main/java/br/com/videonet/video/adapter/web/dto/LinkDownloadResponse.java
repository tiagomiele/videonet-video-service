package br.com.videonet.video.adapter.web.dto;

import br.com.videonet.video.usecase.video.UrlAssinada;
import java.time.Instant;

public record LinkDownloadResponse(String url, Instant expiraEm) {

  public static LinkDownloadResponse de(UrlAssinada url) {
    return new LinkDownloadResponse(url.url(), url.expiraEm());
  }
}
