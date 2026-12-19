# IPTV Player para TV (TCL)

App Android para Android TV / Google TV, controlado só com o controle remoto.
Ele abre a interface em `app/src/main/assets/index.html` dentro de uma WebView.

## Antes de tudo: sua TCL aceita APK?
- TCL com **Google TV** ou **Android TV**: aceita. Siga este guia.
- TCL com **Roku TV**: NÃO aceita APK. Use o app do próprio Roku ou espelhe a tela do celular.
- TCL com **Fire TV**: aceita, mas a instalação é um pouco diferente (use o app Downloader).

Para saber: a tela inicial com o logo do Google TV/Android TV indica que aceita.

## Passo 1 – Gerar o APK (escolha UM caminho)

### A) Pela internet, sem instalar nada (GitHub)
1. Crie uma conta grátis em github.com e um repositório novo (privado serve).
2. Envie todo o conteúdo desta pasta para o repositório (botão "Add file > Upload files").
   A pasta `.github` precisa ir junto.
3. Abra a aba **Actions**, escolha **Build APK** e clique em **Run workflow**.
4. Em cerca de 5 minutos, abra a execução concluída e baixe o arquivo **iptv-player-apk** (é um zip com o `app-debug.apk`).

### B) No computador, com Android Studio
1. Instale o Android Studio (developer.android.com/studio).
2. Abra esta pasta (File > Open) e espere o Gradle sincronizar.
3. Menu **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
4. O arquivo fica em `app/build/outputs/apk/debug/app-debug.apk`.

## Passo 2 – Instalar na TV

### Opção 1: app Downloader (mais simples, sem computador)
1. Na TV, instale o app **Downloader** (loja de apps).
2. Em Configurações > Privacidade (ou Segurança) > **Apps de fontes desconhecidas**, permita o Downloader.
3. Coloque o `app-debug.apk` num link (Google Drive/Dropbox com link direto) e digite o link no Downloader.
4. Instale quando solicitado.

### Opção 2: pen drive
1. Copie o APK para um pen drive e ligue na TV.
2. Instale um gerenciador de arquivos (ex.: File Commander ou X-plore) e permita "fontes desconhecidas" para ele.
3. Abra o APK pelo gerenciador e instale.

### Opção 3: ADB pela rede (computador)
1. Na TV: Configurações > Sistema > Sobre > clique 7 vezes em "Versão do build" para liberar Opções do desenvolvedor.
2. Em Opções do desenvolvedor, ative **Depuração USB / Depuração de rede**.
3. No computador: `adb connect IP_DA_TV:5555` e depois `adb install app-debug.apk`.

O app aparece na tela inicial como **IPTV Player**.

## Controle remoto
- Setas: navegar. OK: selecionar.
- Dentro do player: cima/baixo troca de canal; esquerda/direita pula 10s em filmes e episódios; OK pausa e mostra os controles.
- Voltar: fecha o player, depois volta da série para a lista.
- Teclas de mídia e CH+/CH- do controle também funcionam.
- Digitar a URL, usuário e senha usa o teclado na tela da TV. Os dados ficam salvos, e nas próximas vezes o app entra sozinho.

## Se algo não funcionar
- Tela branca ou vídeo não toca: atualize **Android System WebView** e **Google Chrome** na loja de apps da TV.
- Canal não abre: o servidor precisa liberar saída em HLS (.m3u8).
- Filmes em MKV podem não tocar em algumas TVs.
