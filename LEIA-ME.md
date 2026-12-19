# IPTV Player — app Android nativo (BTV X / BTV E10 / BTV E13, TCL, boxes Android)

Versão 2.0: app 100% nativo (sem WebView, sem HTML). As telas, o login e o player
são feitos com componentes do próprio Android, usando o ExoPlayer (Media3) do
Google para o vídeo.

## O que mudou da versão anterior (importante)
- **Sem WebView:** a versão 1 rodava uma página web dentro do app. Essa versão
  reescreve tudo nativo, o que resolve o problema de ficar travado em
  "Conectando…": agora toda chamada de rede tem um limite de 15 segundos, então
  se o servidor não responder, aparece uma mensagem de erro em vez de travar.
- **Perfis (várias listas salvas):** a tela inicial agora mostra as listas
  salvas. Toque em "+ Adicionar lista" para cadastrar uma nova, e toque em uma
  lista existente para entrar direto com os dados salvos. Pressione e segure
  sobre uma lista para Editar ou Remover.
- **Forçar áudio estéreo (2.0):** dentro do player há um botão
  "Áudio: Original / Áudio: Estéreo 2.0". Ative quando o som vier cortado,
  ausente ou distorcido, por causa de um canal com áudio 5.1 que o aparelho
  (como a BTV10) não reproduz corretamente.

## Antes de instalar: desinstale a versão antiga
Como o pacote (`br.com.iptvtv`) é o mesmo, mas a assinatura do APK gerado nesta
nova compilação é diferente da anterior, a instalação por cima falha com um
erro de "conflito de assinatura". Desinstale o app antigo antes de instalar
este (Configurações do box/TV → Apps → IPTV Player → Desinstalar).

## Passo 1 – Gerar o APK (escolha UM caminho)

### A) Pela internet, sem instalar nada (GitHub Actions)
1. Envie todo o conteúdo desta pasta para o seu repositório (a pasta `.github`
   precisa ir junto — no Explorador de Arquivos do Windows, ative "Itens
   ocultos" em Exibir, ou no Mac aperte Cmd+Shift+ponto, para enxergá-la antes
   de arrastar).
2. Aba **Actions** → **Build APK** → **Run workflow** → **Run workflow**.
3. Espere o ✅ verde (alguns minutos) e baixe **iptv-player-apk** em
   **Artifacts**. Dentro do zip está o `app-debug.apk`.

### B) No computador, com Android Studio
1. Abra esta pasta com **File > Open**.
2. **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
3. O arquivo fica em `app/build/outputs/apk/debug/app-debug.apk`.

## Passo 2 – Instalar no box/TV
- **Pen drive:** copie o `app-debug.apk`, conecte no aparelho e abra pelo
  gerenciador de arquivos.
- **X-Plore (pela rede):** instale o X-Plore no box, ative o compartilhamento
  de rede dele e envie o APK pelo endereço que ele mostra.
- **ADB:** `adb connect IP_DO_APARELHO:5555` e depois `adb install app-debug.apk`.

Permita "instalar de fontes desconhecidas" quando o sistema pedir.

## Como usar
1. Abra o app **IPTV Player**. Na primeira vez, toque em **+ Adicionar lista**.
2. Preencha um nome (para identificar depois), a URL do servidor (ex.:
   `http://maxplayer.top`), o usuário e a senha. Toque em **Salvar e entrar**.
3. Use as abas **Canais / Filmes / Séries**, as categorias à esquerda e a
   busca para encontrar o que quiser.
4. Dentro do player: **Anterior/Próximo** troca de canal ou episódio,
   **−10s/+10s** ajustam a posição, e o botão redondo pausa/retoma.
   No controle remoto: cima/baixo trocam de canal quando os controles estão
   escondidos; esquerda/direita pulam 10s; Voltar fecha o player.
5. Se o som vier errado (sem áudio, cortado ou distorcido), abra os controles
   do player e toque em **Áudio: Original** para mudar para
   **Áudio: Estéreo 2.0**. Essa escolha fica salva para as próximas vezes.
6. Se um vídeo não tocar (formato não suportado), toque em **Player externo**
   para abrir no VLC, MX Player ou no player do próprio aparelho.

## Perfis — várias listas
- Toque em uma lista salva para entrar com ela.
- Pressione e segure sobre uma lista para **Editar** (corrigir usuário/senha)
  ou **Remover**.
- Use **Trocar lista**, no topo da tela de navegação, para voltar à lista de
  perfis sem precisar digitar tudo de novo.

## Se o build do GitHub Actions falhar
Esta versão usa bibliotecas novas (Media3/ExoPlayer) que a versão anterior não
usava. Se aparecer um erro vermelho na aba Actions, copie o texto do passo
marcado e me envie — como o pipeline de build já está funcionando (Gradle,
Java, SDK padrão do runner), qualquer erro novo tende a ser pontual, só no
código Java, e fácil de ajustar.
