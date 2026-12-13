<div align="center">

# 💜 Nexus Launcher

<img src="./app_mojo/src/main/assets/nexus-logo.webp" width="150" alt="Logo Nexus Launcher">

**Seu Minecraft, do seu jeito.**

Launcher de Minecraft: Java Edition para Android — em desenvolvimento ativo.

</div>

---

## 🚧 Estado do projeto

O **Nexus Launcher ainda está em desenvolvimento**. Este repositório está sendo adaptado a partir da base do MojoLauncher para receber a identidade, a interface e os recursos próprios do Nexus.

**Ainda não é uma versão estável ou pronta para uso diário.** A compilação do projeto, a inicialização real do Minecraft e a compatibilidade de cada renderizador precisam ser verificadas em dispositivo Android antes de serem consideradas concluídas.

## 🎯 Objetivo

Criar um launcher Android com:

- Interface própria do Nexus Launcher.
- Seleção e gerenciamento de versões do Minecraft.
- Suporte planejado a diferentes runtimes Java e renderizadores.
- Integração com Forge e outros componentes de modificação, conforme compatibilidade.
- Configurações de desempenho e controles adaptadas a dispositivos móveis.
- Fluxo confiável de instalação e inicialização do jogo.

Os itens acima representam objetivos do projeto; não significam que todos já estejam implementados ou validados.

## 🛠️ Desenvolvimento

O trabalho está sendo organizado em etapas:

- [ ] Substituir a interface herdada por uma interface própria do Nexus (ainda não iniciada).
- [x] Atualizar nome, ícone e identidade visual do aplicativo.
- [ ] Revisar a integração entre interface, instalação e inicialização.
- [ ] Validar JVM e runtimes Android/ARM64.
- [ ] Validar carregamento dos componentes nativos, incluindo GLFW, LWJGL e áudio.
- [ ] Testar os renderizadores individualmente em dispositivos reais.
- [ ] Revisar gerenciamento de versões, contas, arquivos e controles.
- [ ] Executar testes de regressão e corrigir falhas antes de uma versão pública.

## 🔄 Migração da interface

A identidade do aplicativo foi atualizada para **Nexus Launcher**. A remoção integral das telas antigas ainda está pendente: a tela inicial, autenticação, configurações, instalação de versões e controles estão conectados ao fluxo de inicialização. Em especial, a tela principal aciona o sinal usado para iniciar o jogo. Remover esses componentes antes de substituí-los deixaria o aplicativo sem o fluxo de entrada funcional.

Por isso, nesta etapa foram preservados os componentes de interface necessários ao funcionamento. **A nova interface não foi criada** e a substituição das telas antigas permanece pendente.

O identificador interno do pacote Android foi mantido para evitar uma mudança incompatível com instalações existentes e seus dados.

## 📱 Plataforma

- **Plataforma principal:** Android.
- **Arquitetura prioritária:** ARM64.
- **Experiência de uso:** dispositivos móveis, com foco em interface adaptável.

A compatibilidade final dependerá dos testes realizados em cada dispositivo, versão do Android, runtime e renderizador.

## 🧱 Base técnica e créditos

O projeto utiliza como ponto de partida o código do [MojoLauncher](https://github.com/MojoLauncher/MojoLauncher), que por sua vez tem relação com o [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher).

O repositório também contém componentes de terceiros, bibliotecas e código nativo. Seus respectivos créditos e licenças devem ser preservados. Consulte o arquivo [LICENSE](./LICENSE) e as licenças dos componentes de terceiros antes de reutilizar ou redistribuir partes do projeto.

## 📦 Compilação

A compilação é destinada a um ambiente com Android SDK, Android NDK e ferramentas Gradle compatíveis. Em um ambiente de desenvolvimento configurado, o comando inicial é:

```bash
./gradlew :app_mojo:assembleDebug
```

Esse comando é apenas a instrução de build do projeto; não representa confirmação de que a compilação atual esteja passando.

## 🤝 Contribuição

Contribuições são bem-vindas. Antes de propor alterações:

1. Explique o problema ou recurso.
2. Preserve os créditos e as licenças dos componentes existentes.
3. Evite remover código nativo ou sistemas de inicialização sem verificar suas dependências.
4. Inclua informações de teste e logs quando relatar uma falha.

## ⚠️ Aviso

Nexus Launcher é um projeto independente e não é afiliado, endossado ou mantido pela Mojang ou Microsoft. Minecraft é uma marca de seus respectivos titulares.

---

<div align="center">

**Nexus Launcher — em desenvolvimento.**

</div>
