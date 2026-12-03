package br.com.videonet.video.usecase.video;

import java.time.Instant;

public record UrlAssinada(String url, Instant expiraEm) {}
