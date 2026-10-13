/**
 * Persistência: PostgreSQL, com o schema versionado pelo Flyway
 * ({@code db/migration}). Implementa as portas de repositório de
 * {@code orcamix-application} com SQL explícito sobre o JDBC do Spring.
 *
 * <p>Toda consulta filtra por {@code estabelecimento_id}, e toda referência
 * entre tabelas é composta com ele: o filtro está escrito em cada comando, e o
 * banco recusa a linha que apontasse para dado de outro restaurante. As únicas
 * consultas sem restaurante são as de design: busca por e-mail (o login) e por
 * token de link público — e elas devolvem o restaurante dono junto.
 *
 * <p>Aggregates (contagem, cotação, pedido) são lidos e gravados inteiros. A
 * leitura trava a linha-raiz ({@code for update}), para que dois funcionários
 * ou dois fornecedores respondendo ao mesmo tempo não se atropelem: o segundo
 * espera o primeiro gravar e lê o resultado dele.
 */
package br.com.kvmsystem.orcamix.persistence;
