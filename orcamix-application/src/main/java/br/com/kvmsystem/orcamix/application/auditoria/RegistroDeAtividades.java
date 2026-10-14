package br.com.kvmsystem.orcamix.application.auditoria;

import br.com.kvmsystem.orcamix.application.port.AtividadeRepository;
import br.com.kvmsystem.orcamix.application.port.SessaoAtual;
import br.com.kvmsystem.orcamix.domain.auditoria.Atividade;
import br.com.kvmsystem.orcamix.domain.auditoria.Autor;
import br.com.kvmsystem.orcamix.domain.auditoria.TipoDeAtividade;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;

import java.time.Clock;

/**
 * Anota na trilha o que acabou de acontecer. Os casos de uso chamam dentro da
 * mesma transação da mudança: ou ficam as duas coisas, ou nenhuma — não existe
 * mudança sem registro, nem registro de mudança que não aconteceu.
 */
public final class RegistroDeAtividades {

    private final AtividadeRepository atividades;
    private final SessaoAtual sessao;
    private final Clock relogio;

    public RegistroDeAtividades(AtividadeRepository atividades, SessaoAtual sessao, Clock relogio) {
        this.atividades = atividades;
        this.sessao = sessao;
        this.relogio = relogio;
    }

    /** Feito pelo usuário logado no restaurante. */
    public void peloUsuario(EstabelecimentoId estabelecimento, TipoDeAtividade tipo, String detalhe) {
        por(estabelecimento, sessao.autorNo(estabelecimento), tipo, detalhe);
    }

    /** Feito por quem a operação já conhece: o funcionário ou o fornecedor do link, o usuário no login. */
    public void por(EstabelecimentoId estabelecimento, Autor autor, TipoDeAtividade tipo, String detalhe) {
        atividades.add(estabelecimento, Atividade.registrar(relogio.instant(), autor, tipo, detalhe));
    }
}
