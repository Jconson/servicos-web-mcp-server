package br.edu.ifpr.mcp_server.services.files;

/**
 * Representa os metadados básicos de um arquivo do sistema.
 * <p>
 * Utiliza {@code record} do Java para garantir imutabilidade e simplicidade
 * (princípios KISS e ausência de bibliotecas geradoras de código como Lombok).
 * </p>
 *
 * @param fileName        Nome completo do arquivo (incluindo extensão).
 * @param absolutePath    Caminho absoluto normalizado do arquivo.
 * @param sizeInBytes     Tamanho exato do arquivo em bytes.
 * @param formattedSize   Tamanho formatado de forma legível (B, KB, MB, GB).
 * @param extension       Extensão do arquivo (ou "Sem extensão" caso não possua).
 * @param lastModified    Data e hora da última modificação formatada.
 * @param readable        Indica se o arquivo possui permissão de leitura.
 * @param writable        Indica se o arquivo possui permissão de escrita.
 */
public record FileInfo(
        String fileName,
        String absolutePath,
        long sizeInBytes,
        String formattedSize,
        String extension,
        String lastModified,
        boolean readable,
        boolean writable) {
}