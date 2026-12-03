package br.com.videonet.video.integracao;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

/** Faz o papel do Auth Service nos testes: publica a JWKS e assina tokens RS256. */
public final class Tokens {

  public static final String EMISSOR = "videonet-auth-service";
  public static final String AUDIENCIA = "videonet";

  private static final RSAKey CHAVE = gerar();
  private static final HttpServer JWKS = servir();

  private Tokens() {}

  public static String jwksUrl() {
    return "http://localhost:" + JWKS.getAddress().getPort() + "/.well-known/jwks.json";
  }

  public static String para(String usuarioId, String email) {
    return assinar(usuarioId, email, EMISSOR, AUDIENCIA, CHAVE);
  }

  public static String comAudiencia(String usuarioId, String audiencia) {
    return assinar(usuarioId, usuarioId + "@exemplo.com", EMISSOR, audiencia, CHAVE);
  }

  public static String assinadoPorOutraChave(String usuarioId) {
    return assinar(usuarioId, usuarioId + "@exemplo.com", EMISSOR, AUDIENCIA, gerar());
  }

  private static String assinar(
      String usuarioId, String email, String emissor, String audiencia, RSAKey chave) {
    Instant agora = Instant.now();
    JWTClaimsSet.Builder claims =
        new JWTClaimsSet.Builder()
            .subject(usuarioId)
            .issuer(emissor)
            .audience(audiencia)
            .issueTime(Date.from(agora))
            .expirationTime(Date.from(agora.plusSeconds(3600)))
            .claim("nome", "Usuário " + usuarioId);
    if (email != null) {
      claims.claim("email", email);
    }
    try {
      SignedJWT jwt =
          new SignedJWT(
              new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(chave.getKeyID()).build(),
              claims.build());
      jwt.sign(new RSASSASigner(chave));
      return jwt.serialize();
    } catch (JOSEException e) {
      throw new IllegalStateException(e);
    }
  }

  private static RSAKey gerar() {
    try {
      return new RSAKeyGenerator(2048).keyIDFromThumbprint(true).generate();
    } catch (JOSEException e) {
      throw new IllegalStateException(e);
    }
  }

  private static HttpServer servir() {
    try {
      HttpServer servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
      byte[] corpo = new JWKSet(CHAVE.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
      servidor.createContext(
          "/.well-known/jwks.json",
          troca -> {
            troca.getResponseHeaders().add("Content-Type", "application/json");
            troca.sendResponseHeaders(200, corpo.length);
            try (OutputStream saida = troca.getResponseBody()) {
              saida.write(corpo);
            }
          });
      servidor.start();
      return servidor;
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }
}
