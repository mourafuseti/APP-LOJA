# Loja Plus Multi — PDV Android

Sistema completo de Ponto de Venda (PDV) para gestão de pequenas lojas, desenvolvido em Kotlin para Android.

---

## Funcionalidades

### PDV / Caixa
- Venda com carrinho: adicione produtos por busca ou leitura de código de barras
- Desconto por item e desconto geral na venda
- Associação de cliente à venda
- Formas de pagamento: dinheiro, cartão de débito, cartão de crédito e PIX
- Cálculo de troco automático
- Cupom de venda com resumo detalhado
- Abertura e fechamento de caixa com registro de saldo

### Produtos
- Cadastro completo: nome, categoria, código de barras, preço de venda, custo e observação
- **Foto do produto** — câmera ou galeria
- Leitor de código de barras integrado (CameraX + ML Kit)
- Alerta de estoque baixo (badge "BAIXO" na lista)
- Reposição de estoque direto pelo cadastro
- Busca em tempo real por nome, código ou categoria

### Clientes
- Cadastro com nome, telefone, e-mail e endereço
- Busca em tempo real
- Histórico de compras por cliente

### Vendas
- Lista de todas as vendas com status (concluída / cancelada)
- Resumo do dia: total de vendas e valor faturado
- Cancelamento de venda com reposição de estoque automática

### Relatórios
- Produtos mais vendidos (quantidade e receita por período)
- Total do dia e total acumulado no Home

### Configurações
- Perfil da loja: nome, telefone, endereço e logo
- Tema escuro
- Limite de alerta de estoque configurável
- Backup e restauração completa (JSON) — compartilhável via WhatsApp, Drive ou e-mail
- Proteção por senha com pergunta secreta para recuperação

---

## Stack Técnica

| Camada | Tecnologia |
|---|---|
| Linguagem | Kotlin 2.0.21 |
| UI | Fragments + Navigation Component + Material 3 |
| Arquitetura | MVVM (ViewModel + StateFlow + LiveData) |
| Banco de dados | Room 2.6.1 (SQLite local) |
| Câmera / Barcode | CameraX + ML Kit Barcode Scanning |
| Build | Gradle + KSP |
| Min SDK | 26 (Android 8.0) |
| Target SDK | 35 (Android 15) |

---

## Como compilar

```bash
git clone https://github.com/mourafuseti/APP-LOJA.git
cd APP-LOJA
./gradlew assembleDebug
```

O APK gerado fica em `app/build/outputs/apk/debug/app-debug.apk`.

---

## Banco de Dados

O banco Room e 100% local — nenhum dado e enviado para servidores externos. Versao atual: 5.

| Migracao | Alteracao |
|---|---|
| 1 → 2 | Campos extras em produtos |
| 2 → 3 | Tabela cash_sessions (controle de caixa) |
| 3 → 4 | Campos de seguranca / login |
| 4 → 5 | Coluna photoUri em produtos |

---

## Desenvolvido por

**websistemasbr.com** — Empresa de solucoes web e aplicativos  
Telefone: (35) 99903-7763

---

## Licenca

Uso privado. Todos os direitos reservados.
