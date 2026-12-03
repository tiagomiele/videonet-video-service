CREATE TABLE videos (
    id                 UUID         PRIMARY KEY,
    usuario_id         VARCHAR(64)  NOT NULL,
    email_usuario      VARCHAR(254) NOT NULL,
    nome_usuario       VARCHAR(120),
    nome_arquivo       VARCHAR(255) NOT NULL,
    tamanho_bytes      BIGINT       NOT NULL,
    status             VARCHAR(20)  NOT NULL,
    objeto_zip         VARCHAR(300),
    quantidade_frames  INTEGER,
    motivo_erro        VARCHAR(500),
    criado_em          TIMESTAMPTZ  NOT NULL,
    atualizado_em      TIMESTAMPTZ  NOT NULL,
    CONSTRAINT ck_videos_status
        CHECK (status IN ('AGUARDANDO_UPLOAD', 'NA_FILA', 'PROCESSANDO', 'CONCLUIDO', 'ERRO'))
);

CREATE INDEX ix_videos_usuario_criado_em ON videos (usuario_id, criado_em DESC);

CREATE TABLE mensagens_processadas (
    message_id     VARCHAR(100) PRIMARY KEY,
    processada_em  TIMESTAMPTZ  NOT NULL
);
