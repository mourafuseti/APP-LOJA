# Loja Plus Multi — PDV Android

Sistema completo de Ponto de Venda (PDV) para pequenos comércios, desenvolvido nativamente para Android.

## Funcionalidades

### PDV / Vendas
- Carrinho de compras com controle de quantidade
- Busca de produto por nome ou código de barras
- Scanner de código de barras via câmera (CameraX + ML Kit)
- Seleção de cliente opcional
- **Desconto por valor fixo (R$) ou percentual (%)**
- **Múltiplas formas de pagamento na mesma venda**
- Calculadora de troco automática
- Gorjeta configurável (5%, 10%, 15% ou personalizado)
- Cupom não fiscal com impressão e compartilhamento

### Controle de Caixa
- **Abertura de caixa com fundo inicial**
- Acompanhamento de vendas em tempo real por forma de pagamento
- **Fechamento com relatório de diferença de caixa**
- Histórico de sessões

### Relatórios
- Histórico completo de vendas
- Filtros: Hoje, Ontem, 7 dias, data específica
- Reabertura de qualquer cupom para visualização, impressão e compartilhamento
- **Cancelamento de venda com restauração de estoque**
- Impressão do relatório do período (HTML + PrintManager)

### Produtos
- Cadastro completo com nome, preço, custo, estoque, categoria e código de barras
- Alerta de estoque baixo configurável
- Reposição de estoque

### Clientes
- Cadastro com nome, telefone, e-mail, CPF, endereço
- Busca rápida por qualquer campo

### Configurações
- Logo e nome da loja (aparece nos cupons)
- Modo escuro (Dark Mode)
- **Proteção com login e senha (SHA-256)**
- **Pergunta secreta para recuperação de senha**
- **Senha mestra de emergência**
- Backup/restauração em JSON via WhatsApp, Drive ou qualquer app
- Alerta de estoque baixo ajustável

## Stack Técnica

| Camada | Tecnologia |
|---|---|
| Linguagem | Kotlin |
| Arquitetura | MVVM + Repository |
| Banco de dados | Room (SQLite) |
| Navegação | Navigation Component 2.8.x |
| UI | Material Design 3 |
| Scanner | CameraX 1.4.1 + ML Kit Barcode 17.3.0 |
| Impressão | WebView + Android PrintManager |
| Backup | JSON nativo (`org.json`) |
| Segurança | SHA-256 (java.security.MessageDigest) |

## Requisitos

- Android 8.0+ (API 26)
- Câmera (opcional — para scanner de código de barras)
- Impressora Bluetooth/Wi-Fi compatível com Android Print

## Configuração

1. Clone o repositório
2. Abra no Android Studio
3. Sincronize o Gradle
4. Execute no dispositivo ou emulador (API 26+)

> **Nota:** O arquivo `local.properties` não é incluído no repositório. O Android Studio cria automaticamente com o caminho do SDK.

## Versão

`v1.0` — Banco de dados versão 4

---

Desenvolvido com Android Studio · Kotlin · Material Design 3
