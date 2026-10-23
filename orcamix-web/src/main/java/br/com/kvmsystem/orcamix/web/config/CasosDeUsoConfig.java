package br.com.kvmsystem.orcamix.web.config;

import br.com.kvmsystem.orcamix.application.auditoria.RegistroDeAtividades;
import br.com.kvmsystem.orcamix.application.auditoria.TrilhaDeAuditoria;
import br.com.kvmsystem.orcamix.application.cadastro.CadastroDeFornecedores;
import br.com.kvmsystem.orcamix.application.cadastro.CadastroDeFuncionarios;
import br.com.kvmsystem.orcamix.application.cadastro.CadastroDeItens;
import br.com.kvmsystem.orcamix.application.conta.AdministracaoDeContas;
import br.com.kvmsystem.orcamix.application.conta.Autenticacao;
import br.com.kvmsystem.orcamix.application.contagem.ContagemDeEstoque;
import br.com.kvmsystem.orcamix.application.contagem.ListasDeContagem;
import br.com.kvmsystem.orcamix.application.contagem.PaginaDeContagem;
import br.com.kvmsystem.orcamix.application.cotacao.PaginaDeCotacao;
import br.com.kvmsystem.orcamix.application.cotacao.PainelDeComparacao;
import br.com.kvmsystem.orcamix.application.cotacao.RodadaDeCotacao;
import br.com.kvmsystem.orcamix.application.pagamento.AcessoDaConta;
import br.com.kvmsystem.orcamix.application.pagamento.Assinaturas;
import br.com.kvmsystem.orcamix.application.pedido.FechamentoDePedidos;
import br.com.kvmsystem.orcamix.application.port.Cobranca;
import br.com.kvmsystem.orcamix.application.port.CodificadorDeSenha;
import br.com.kvmsystem.orcamix.application.port.EnderecosPublicos;
import br.com.kvmsystem.orcamix.application.port.EstabelecimentoRepository;
import br.com.kvmsystem.orcamix.application.port.GeradorDeToken;
import br.com.kvmsystem.orcamix.application.port.TransactionRunner;
import br.com.kvmsystem.orcamix.application.importacao.ImportacaoDePlanilha;
import br.com.kvmsystem.orcamix.application.semana.AndamentoDaSemana;
import br.com.kvmsystem.orcamix.application.semana.IndicadoresDaSemana;
import br.com.kvmsystem.orcamix.application.whatsapp.MensagemWhatsapp;
import br.com.kvmsystem.orcamix.persistence.PersistenciaJdbc;
import br.com.kvmsystem.orcamix.web.seguranca.CodificadorBcrypt;
import br.com.kvmsystem.orcamix.web.seguranca.SessaoDoSpring;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;

import java.net.URI;
import java.time.Clock;

/**
 * Monta os casos de uso com a persistência e as portas da camada web. É o
 * único lugar que conhece as duas pontas; os controladores só recebem casos de
 * uso prontos.
 */
@Configuration(proxyBeanMethods = false)
class CasosDeUsoConfig {

    @Bean
    PersistenciaJdbc persistencia(JdbcClient jdbc, PlatformTransactionManager gerenteDeTransacao) {
        return new PersistenciaJdbc(jdbc, gerenteDeTransacao);
    }

    @Bean
    TransactionRunner transacao(PersistenciaJdbc persistencia) {
        return persistencia.transacao();
    }

    @Bean
    EstabelecimentoRepository estabelecimentos(PersistenciaJdbc persistencia) {
        return persistencia.estabelecimentos();
    }

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }

    @Bean
    CodificadorDeSenha codificadorDeSenha() {
        return new CodificadorBcrypt();
    }

    @Bean
    GeradorDeToken geradorDeToken() {
        return GeradorDeToken.seguro();
    }

    @Bean
    MensagemWhatsapp mensagemWhatsapp() {
        return new MensagemWhatsapp();
    }

    @Bean
    EnderecosPublicos enderecosPublicos(PropriedadesOrcaMix propriedades) {
        return new EnderecosPublicosPorConfiguracao(propriedades.urlPublica());
    }

    @Bean
    RegistroDeAtividades registroDeAtividades(PersistenciaJdbc p, Clock relogio) {
        return new RegistroDeAtividades(p.atividades(), new SessaoDoSpring(), relogio);
    }

    @Bean
    TrilhaDeAuditoria trilhaDeAuditoria(PersistenciaJdbc p, RegistroDeAtividades registro) {
        return new TrilhaDeAuditoria(p.atividades(), registro);
    }

    @Bean
    AdministracaoDeContas administracaoDeContas(PersistenciaJdbc p, CodificadorDeSenha codificador,
                                                TransactionRunner transacao) {
        return new AdministracaoDeContas(p.estabelecimentos(), p.usuarios(), codificador, transacao);
    }

    @Bean
    Autenticacao autenticacao(PersistenciaJdbc p, CodificadorDeSenha codificador, RegistroDeAtividades registro) {
        return new Autenticacao(p.usuarios(), codificador, registro);
    }

    @Bean
    CadastroDeItens cadastroDeItens(PersistenciaJdbc p, TransactionRunner transacao, RegistroDeAtividades registro) {
        return new CadastroDeItens(p.itens(), transacao, registro);
    }

    @Bean
    CadastroDeFornecedores cadastroDeFornecedores(PersistenciaJdbc p, TransactionRunner transacao,
                                                  RegistroDeAtividades registro) {
        return new CadastroDeFornecedores(p.fornecedores(), p.itens(), p.catalogo(), transacao, registro);
    }

    @Bean
    CadastroDeFuncionarios cadastroDeFuncionarios(PersistenciaJdbc p, TransactionRunner transacao,
                                                  RegistroDeAtividades registro) {
        return new CadastroDeFuncionarios(p.funcionarios(), transacao, registro);
    }

    @Bean
    ContagemDeEstoque contagemDeEstoque(PersistenciaJdbc p, TransactionRunner transacao, Clock relogio,
                                        RegistroDeAtividades registro) {
        return new ContagemDeEstoque(p.contagens(), p.cotacoes(), p.itens(), p.estabelecimentos(), transacao, relogio,
                registro);
    }

    @Bean
    ListasDeContagem listasDeContagem(PersistenciaJdbc p, GeradorDeToken tokens, EnderecosPublicos enderecos,
                                      TransactionRunner transacao, MensagemWhatsapp mensagens,
                                      RegistroDeAtividades registro) {
        return new ListasDeContagem(p.contagens(), p.itens(), p.funcionarios(), tokens, enderecos, transacao,
                mensagens, registro);
    }

    @Bean
    PaginaDeContagem paginaDeContagem(PersistenciaJdbc p, TransactionRunner transacao, Clock relogio,
                                      RegistroDeAtividades registro) {
        return new PaginaDeContagem(p.contagens(), p.itens(), p.funcionarios(), p.estabelecimentos(), transacao,
                relogio, registro);
    }

    @Bean
    RodadaDeCotacao rodadaDeCotacao(PersistenciaJdbc p, GeradorDeToken tokens, EnderecosPublicos enderecos,
                                    TransactionRunner transacao, Clock relogio, MensagemWhatsapp mensagens,
                                    RegistroDeAtividades registro) {
        return new RodadaDeCotacao(p.contagens(), p.itens(), p.fornecedores(), p.catalogo(), p.cotacoes(),
                p.estabelecimentos(), tokens, enderecos, transacao, relogio, mensagens, registro);
    }

    @Bean
    PaginaDeCotacao paginaDeCotacao(PersistenciaJdbc p, TransactionRunner transacao, Clock relogio,
                                    RegistroDeAtividades registro) {
        return new PaginaDeCotacao(p.cotacoes(), p.itens(), p.fornecedores(), p.estabelecimentos(), transacao,
                relogio, registro);
    }

    @Bean
    PainelDeComparacao painelDeComparacao(PersistenciaJdbc p, TransactionRunner transacao,
                                          RegistroDeAtividades registro) {
        return new PainelDeComparacao(p.cotacoes(), p.itens(), p.fornecedores(), p.historico(), transacao,
                registro);
    }

    @Bean
    FechamentoDePedidos fechamentoDePedidos(PersistenciaJdbc p, PainelDeComparacao painel,
                                            TransactionRunner transacao, Clock relogio, MensagemWhatsapp mensagens,
                                            RegistroDeAtividades registro) {
        return new FechamentoDePedidos(p.cotacoes(), p.pedidos(), p.itens(), p.fornecedores(), p.historico(),
                p.estabelecimentos(), painel, transacao, relogio, mensagens, registro);
    }

    @Bean
    AndamentoDaSemana andamentoDaSemana(PersistenciaJdbc p) {
        return new AndamentoDaSemana(p.contagens(), p.cotacoes());
    }

    @Bean
    IndicadoresDaSemana indicadoresDaSemana(PersistenciaJdbc p) {
        return new IndicadoresDaSemana(p.pedidos(), p.contagens(), p.historico());
    }

    @Bean
    ImportacaoDePlanilha importacaoDePlanilha(PersistenciaJdbc p, TransactionRunner transacao, Clock relogio,
                                              RegistroDeAtividades registro) {
        return new ImportacaoDePlanilha(p.itens(), p.contagens(), p.estabelecimentos(), transacao, relogio, registro);
    }

    @Bean
    Assinaturas assinaturas(AdministracaoDeContas contas, PersistenciaJdbc p, Cobranca cobranca,
                            TransactionRunner transacao, Clock relogio, PropriedadesOrcaMix propriedades) {
        return new Assinaturas(contas, p.assinaturas(), cobranca, transacao, relogio,
                URI.create(propriedades.urlPublica()));
    }

    @Bean
    AcessoDaConta acessoDaConta(PersistenciaJdbc p, Clock relogio) {
        return new AcessoDaConta(p.assinaturas(), relogio);
    }
}
