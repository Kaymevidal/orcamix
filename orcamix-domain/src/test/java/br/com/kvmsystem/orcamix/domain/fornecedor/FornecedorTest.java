package br.com.kvmsystem.orcamix.domain.fornecedor;

import br.com.kvmsystem.orcamix.domain.item.ItemId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FornecedorTest {

    @ParameterizedTest
    @ValueSource(strings = {"+5515999998888", "+551532221100", "+14155552671"})
    void aceitaTelefoneE164(String telefone) {
        assertThat(Fornecedor.novo("Hortifruti Silva", telefone).telefoneWhatsapp()).isEqualTo(telefone);
    }

    @ParameterizedTest(name = "rejeita \"{0}\"")
    @ValueSource(strings = {
            "15999998888",          // sem + e código do país
            "+55 15 99999-8888",    // formatado
            "(15) 99999-8888",
            "+0515999998888",       // código de país não começa com 0
            "+55",                  // curto demais
            "+5515999998888123456", // longo demais
            "",
    })
    void rejeitaTelefoneForaDoE164(String telefone) {
        assertThatThrownBy(() -> Fornecedor.novo("Hortifruti Silva", telefone))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void desativarNaoApagaEPodeVoltar() {
        Fornecedor fornecedor = Fornecedor.novo("Hortifruti Silva", "+5515999998888");

        fornecedor.desativar();
        assertThat(fornecedor.ativo()).isFalse();

        fornecedor.reativar();
        assertThat(fornecedor.ativo()).isTrue();
    }

    @Test
    void camposOpcionaisEmBrancoViramNulos() {
        Fornecedor fornecedor = new Fornecedor(FornecedorId.novo(), "Silva", "+5515999998888", "  ", "", true);

        assertThat(fornecedor.email()).isNull();
        assertThat(fornecedor.observacoes()).isNull();
    }

    @ParameterizedTest(name = "embalagem {0} é rejeitada")
    @CsvSource({"0", "-1"})
    void fornecedorItemExigeEmbalagemPositiva(BigDecimal embalagem) {
        assertThatThrownBy(() -> new FornecedorItem(FornecedorId.novo(), ItemId.novo(), null, embalagem))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
