# Fire TV — Rádio e Internet (0.1.0)
Dois aplicativos Android independentes, sem dependências externas de biblioteca. Java nativo e WebView do sistema. Min API 25, target API 32, sem bibliotecas JNI específicas; compatível com ARM/ARM64 onde houver Android WebView funcional. Launcher TV/Leanback, banners 16:9 aprovados.

## Rádio
- Painel acessível para idosos, relógio e data de Brasília; Portal FM 100,5 de Corinto fixa nos favoritos, inicia automaticamente **se houver URL HTTPS identificada**.
- Catálogo dinâmico via API pública de metadados Radio Browser, com até 100 resultados únicos, última verificação positiva, HTTPS, homepage e distribuição por categorias. Prioriza grandes rádios, sem criar URLs fictícias. Não garante identidade/licença de cada registro comunitário, nem 100 estações sempre. A Portal só é auto-resolvida se o registro indicar a homepage exata portalfmcorinto.com.br. Fonte direta oficial ainda não confirmada nesta sessão. Se não encontrada, a interface informa indisponibilidade e permite configurar URL fornecida pela emissora. Não autoseleciona uma Portal diferente.
- MediaPlayer, MediaSession, serviço de áudio em primeiro plano, foco de áudio, reconexão, favoritos, busca, controle remoto. Logotipos carregados como imagens públicas de metadados; textos de reserva.
- Catálogo cacheado; sem gravação de transmissão. Orçamento planejado 50 MB; limpeza de cache temporário.

## Internet
- Tela inicial azul, cinco atalhos em linha, menu lateral, barra de busca, relógio. Google e YouTube configurados; dois Multicanais e Futemax têm atalhos editáveis, sem endereços não validados ou fictícios.
- WebView próprio, abas por URL (uma WebView de cada vez), histórico, favoritos, pesquisa de voz se o Fire OS fornecer reconhecimento, download HTTPS com confirmação e limite, fullscreen, aceleração hardware. Botão físico Voltar dentro de site -> Início; segundo clique no Início -> sair. Página anterior em botão independente. Cursor virtual / foco alternáveis no menu e botão superior.
- Shields inspiradas no modelo de proteção em camadas do Brave (não é o motor Brave): bloqueio preventivo de domínios publicitários e endpoints de anúncios identificáveis do YouTube, CSS em elementos de propaganda, bloqueio de pop-ups e confirmação de redirecionamentos entre sites sem gesto; exceções. Não intercepta TLS e não desativa a validação HTTPS. YouTube pode usar publicidade na mesma infraestrutura de vídeo, que não é garantida pelo WebView; não bloqueamos todos os domínios de vídeo. Não é garantia de bloqueio absoluto. Lista local inicial; atualizações automáticas de filtros ainda pendentes. Orçamento planejado 100 MB; cache temporário limitado ao voltar ao início, cookies preservados.
- Navegação HTTP permitida para sites públicos, conteúdo HTTPS misto bloqueado e downloads exigem HTTPS.

## Compilar
No GitHub, Actions > Fire TV APKs. O fluxo usa Android SDK da máquina de build, Java 17, aapt2, javac, D8, zipalign e apksigner. Localmente, instale JDK, Android SDK plataforma 35, Build Tools e zip, configure ANDROID_HOME e execute:
```bash
bash tools/build.sh
```
Os APKs são produzidos em dist/. Um par de chaves de teste temporário é criado se FIRETV_KEYSTORE não for definido. Para atualizações permanentes, configure um arquivo de assinatura privado e FIRETV_STOREPASS, FIRETV_KEYPASS e FIRETV_ALIAS localmente; no GitHub use secrets FIRETV_KEYSTORE_BASE64, FIRETV_STOREPASS, FIRETV_KEYPASS e FIRETV_ALIAS. Nunca publique chaves. Se APK assinado com uma chave diferente, desinstalação e reinstalação serão necessárias.

## Testes e limitações
Este é um primeiro build funcional em desenvolvimento, sem teste físico do Fire TV. As URLs reais de rádio, bloqueio do YouTube, Alexa, login, rolagem, reprodução, orçamento de armazenamento total e estabilidade precisam de validação no aparelho. Atualização por consulta ao repositório e abertura da publicação oficial; instalação manual/autorizada pelo sistema, sem atualizador separado. A primeira versão ainda não tem assinatura persistente configurada na conta.
Radio Browser: https://api.radio-browser.info/ (metadados públicos; verificação externa não é licença de conteúdo). Portal oficial: https://www.portalfmcorinto.com.br/ e https://linktr.ee/radioportalfmcorinto. As fontes devem ser oficiais ou autorizadas.
