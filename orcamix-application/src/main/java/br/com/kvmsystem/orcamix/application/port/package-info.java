/**
 * Portas: o que os casos de uso precisam do mundo de fora, como interfaces.
 * A persistência e a camada web implementam.
 *
 * <p>Todo repositório de dados do restaurante recebe o {@code EstabelecimentoId}
 * em toda operação. É de propósito: um restaurante nunca vê dado de outro, e
 * com o parâmetro obrigatório, esquecer o filtro é erro de compilação, não
 * vazamento. A única entrada sem restaurante é a busca por token de link
 * público, que devolve o restaurante dono junto ({@link NoEstabelecimento}).
 */
package br.com.kvmsystem.orcamix.application.port;
