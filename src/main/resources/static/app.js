"use strict";

const CHAVE_TOKEN = "videonet.token";
let authUrl = "";
let atualizacao = null;
const ENVIOS_SIMULTANEOS = 4;

const $ = (id) => document.getElementById(id);

function avisar(texto, erro = false) {
  const aviso = $("aviso");
  aviso.textContent = texto;
  aviso.className = erro ? "erro" : "";
  aviso.hidden = !texto;
}

async function mensagemDeErro(resposta) {
  const espera = Number(resposta.headers.get("Retry-After"));
  if (resposta.status === 429 && espera > 0) {
    return `Muitas tentativas. Tente de novo em ${Math.ceil(espera / 60)} min.`;
  }
  try {
    const corpo = await resposta.json();
    return corpo.detail || corpo.title || `erro ${resposta.status}`;
  } catch {
    return `erro ${resposta.status}`;
  }
}

function token() {
  return sessionStorage.getItem(CHAVE_TOKEN);
}

function dadosDoToken(valor) {
  const base64 = valor.split(".")[1].replace(/-/g, "+").replace(/_/g, "/");
  const bytes = Uint8Array.from(atob(base64), (c) => c.charCodeAt(0));
  return JSON.parse(new TextDecoder().decode(bytes));
}

async function api(caminho, opcoes = {}) {
  const resposta = await fetch(caminho, {
    ...opcoes,
    headers: { "Content-Type": "application/json", Authorization: `Bearer ${token()}`, ...(opcoes.headers || {}) },
  });
  if (resposta.status === 401) {
    sair("Sua sessão expirou. Entre novamente.");
    throw new Error("sessão expirada");
  }
  if (!resposta.ok) {
    throw new Error(await mensagemDeErro(resposta));
  }
  return resposta.status === 204 ? null : resposta.json();
}

function mostrarTela() {
  const logado = Boolean(token());
  $("tela-login").hidden = logado;
  $("tela-videos").hidden = !logado;
  $("usuario").hidden = !logado;
  clearInterval(atualizacao);
  if (logado) {
    const dados = dadosDoToken(token());
    $("nome-usuario").textContent = dados.nome || dados.email;
    carregarLista();
    atualizacao = setInterval(carregarLista, 5000);
  }
}

function sair(mensagem = "") {
  sessionStorage.removeItem(CHAVE_TOKEN);
  avisar(mensagem, Boolean(mensagem));
  mostrarTela();
}

async function entrar(evento) {
  evento.preventDefault();
  const dados = Object.fromEntries(new FormData(evento.target));
  const resposta = await fetch(`${authUrl}/auth/login`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(dados),
  });
  if (!resposta.ok) {
    avisar(await mensagemDeErro(resposta), true);
    return;
  }
  sessionStorage.setItem(CHAVE_TOKEN, (await resposta.json()).accessToken);
  evento.target.reset();
  avisar("");
  mostrarTela();
}

async function cadastrar(evento) {
  evento.preventDefault();
  const dados = Object.fromEntries(new FormData(evento.target));
  const resposta = await fetch(`${authUrl}/auth/cadastro`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(dados),
  });
  if (!resposta.ok) {
    avisar(await mensagemDeErro(resposta), true);
    return;
  }
  evento.target.reset();
  avisar("Cadastro feito. Abra o link enviado para o seu e-mail e depois entre.");
}

function enviarArquivo(url, arquivo, aoProgredir) {
  return new Promise((resolve, reject) => {
    const envio = new XMLHttpRequest();
    envio.upload.onprogress = (e) => aoProgredir(e.loaded);
    envio.onload = () => (envio.status < 300 ? resolve() : reject(new Error(`falha no envio (${envio.status})`)));
    envio.onerror = () => reject(new Error("falha de rede no envio do arquivo"));
    envio.open("PUT", url);
    envio.send(arquivo);
  });
}

async function enviarUm(arquivo, aoProgredir) {
  const upload = await api("/videos", {
    method: "POST",
    body: JSON.stringify({ nomeArquivo: arquivo.name, tamanhoBytes: arquivo.size }),
  });
  carregarLista();
  await enviarArquivo(upload.uploadUrl, arquivo, aoProgredir);
  await api(`/videos/${upload.id}/upload-concluido`, { method: "POST" });
  carregarLista();
}

async function enviarVideos(evento) {
  evento.preventDefault();
  const formulario = evento.target;
  const arquivos = Array.from(formulario.arquivo.files);
  const botao = formulario.querySelector("button");
  const progresso = $("progresso");
  const total = arquivos.reduce((soma, a) => soma + a.size, 0) || 1;
  const enviados = arquivos.map(() => 0);
  botao.disabled = true;
  progresso.value = 0;
  progresso.hidden = false;
  try {
    const sessaoDoLote = token();
    const resultados = [];
    let proximo = 0;
    // O link pré-assinado vale 15 min: só é pedido quando o envio do arquivo começa.
    const trabalhador = async () => {
      while (proximo < arquivos.length && token() === sessaoDoLote) {
        const i = proximo++;
        try {
          await enviarUm(arquivos[i], (bytes) => {
            enviados[i] = bytes;
            progresso.value = (enviados.reduce((soma, b) => soma + b, 0) / total) * 100;
          });
          resultados[i] = { status: "fulfilled" };
        } catch (e) {
          resultados[i] = { status: "rejected", reason: e };
        }
      }
    };
    await Promise.all(Array.from({ length: Math.min(ENVIOS_SIMULTANEOS, arquivos.length) }, trabalhador));
    if (token() !== sessaoDoLote) return;
    const falhas = resultados
      .map((r, i) => (r.status === "rejected" ? `"${arquivos[i].name}": ${r.reason.message}` : null))
      .filter(Boolean);
    const ok = arquivos.length - falhas.length;
    if (falhas.length) {
      avisar(`${ok} de ${arquivos.length} vídeo(s) foram para a fila. Falharam: ${falhas.join("; ")}`, true);
    } else {
      avisar(ok === 1 ? `"${arquivos[0].name}" foi para a fila de processamento.`
        : `${ok} vídeos foram para a fila de processamento.`);
    }
    formulario.reset();
    carregarLista();
  } finally {
    progresso.hidden = true;
    botao.disabled = false;
  }
}

async function baixar(id) {
  try {
    const link = await api(`/videos/${id}/download`);
    window.location.href = link.url;
  } catch (e) {
    avisar(e.message, true);
  }
}

function celula(texto) {
  const td = document.createElement("td");
  td.textContent = texto;
  return td;
}

async function carregarLista() {
  let videos;
  try {
    videos = await api("/videos");
  } catch (e) {
    if (token()) avisar(e.message, true);
    return;
  }
  const linhas = videos.map((v) => {
    const tr = document.createElement("tr");
    tr.appendChild(celula(v.nomeArquivo));
    const status = document.createElement("td");
    const etiqueta = document.createElement("span");
    etiqueta.className = `status ${v.status}`;
    etiqueta.textContent = v.status;
    if (v.motivoErro) etiqueta.title = v.motivoErro;
    status.appendChild(etiqueta);
    tr.appendChild(status);
    tr.appendChild(celula(v.quantidadeFrames ?? "-"));
    tr.appendChild(celula(new Date(v.atualizadoEm).toLocaleString("pt-BR")));
    const acoes = document.createElement("td");
    if (v.status === "CONCLUIDO") {
      const botao = document.createElement("button");
      botao.type = "button";
      botao.textContent = "Baixar ZIP";
      botao.onclick = () => baixar(v.id);
      acoes.appendChild(botao);
    } else if (v.motivoErro) {
      acoes.textContent = v.motivoErro;
    }
    tr.appendChild(acoes);
    return tr;
  });
  $("lista").replaceChildren(...linhas);
}

async function iniciar() {
  // Os botões começam desabilitados no HTML: assim o navegador nunca envia o formulário sozinho
  // (com a senha na URL) antes de estes manipuladores existirem.
  $("form-login").addEventListener("submit", entrar);
  $("form-cadastro").addEventListener("submit", cadastrar);
  $("form-upload").addEventListener("submit", enviarVideos);
  $("sair").addEventListener("click", () => sair());
  try {
    authUrl = (await (await fetch("/demo/config")).json()).authUrl;
    while (authUrl.endsWith("/")) authUrl = authUrl.slice(0, -1);
  } catch {
    avisar("Não foi possível carregar a configuração da página. Recarregue.", true);
    return;
  }
  document.querySelectorAll("form button").forEach((b) => { b.disabled = false; });
  mostrarTela();
}

iniciar();
