package br.edu.ifpr.mcp_server.services.files;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Serviço responsável exclusivamente por coletar e formatar informações
 * de um arquivo existente no sistema de arquivos (Princípio da Responsabilidade Única - SRP).
 */
public class FileInfoService {

    // Formato padrão brasileiro de data e hora para facilitar a leitura do retorno
    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss").withZone(ZoneId.systemDefault());

    /**
     * Obtém as informações detalhadas de um arquivo a partir do seu caminho.
     *
     * @param filePath Caminho do arquivo a ser inspecionado.
     * @return Objeto {@link FileInfo} preenchido com os metadados do arquivo.
     * @throws IllegalArgumentException Se o caminho for nulo, não existir ou apontar para um diretório.
     * @throws IOException              Se ocorrer erro de leitura no sistema de arquivos.
     */
    public FileInfo getFileInfo(Path filePath) throws IOException {
        // 1. Validação defensiva da entrada antes de acessar o disco
        validateFilePath(filePath);

        // 2. Coleta dos atributos básicos usando a API moderna java.nio.file
        String fileName = filePath.getFileName().toString();
        String absolutePath = filePath.toAbsolutePath().normalize().toString();
        long sizeInBytes = Files.size(filePath);
        String formattedSize = formatSize(sizeInBytes);
        String extension = extractExtension(fileName);
        String lastModified = formatLastModified(Files.getLastModifiedTime(filePath));
        boolean readable = Files.isReadable(filePath);
        boolean writable = Files.isWritable(filePath);

        // 3. Retorna o objeto imutável com todos os dados consolidados
        return new FileInfo(
                fileName,
                absolutePath,
                sizeInBytes,
                formattedSize,
                extension,
                lastModified,
                readable,
                writable
        );
    }

    /**
     * Valida se o caminho informado é um arquivo regular existente.
     */
    private void validateFilePath(Path filePath) {
        if (filePath == null) {
            throw new IllegalArgumentException("O caminho do arquivo não pode ser nulo.");
        }
        if (!Files.exists(filePath)) {
            throw new IllegalArgumentException("Arquivo não encontrado: " + filePath);
        }
        if (Files.isDirectory(filePath)) {
            throw new IllegalArgumentException("O caminho informado é um diretório, não um arquivo: " + filePath);
        }
    }

    /**
     * Converte um tamanho em bytes para uma representação legível (B, KB, MB ou GB).
     *
     * @param bytes Quantidade de bytes do arquivo.
     * @return String formatada com duas casas decimais quando aplicável.
     */
    public String formatSize(long bytes) {
        if (bytes < 0) {
            throw new IllegalArgumentException("O tamanho em bytes não pode ser negativo.");
        }
        if (bytes < 1024) {
            return bytes + " B";
        }
        double kb = bytes / 1024.0;
        if (kb < 1024) {
            return String.format(Locale.US, "%.2f KB", kb);
        }
        double mb = kb / 1024.0;
        if (mb < 1024) {
            return String.format(Locale.US, "%.2f MB", mb);
        }
        double gb = mb / 1024.0;
        return String.format(Locale.US, "%.2f GB", gb);
    }

    /**
     * Extrai a extensão de um nome de arquivo (ex: "relatorio.pdf" -> ".pdf").
     * Ignora pontos no início do nome (arquivos ocultos como ".gitignore").
     */
    public String extractExtension(String fileName) {
        int lastDotIndex = fileName.lastIndexOf('.');
        if (lastDotIndex <= 0 || lastDotIndex == fileName.length() - 1) {
            return "Sem extensão";
        }
        return fileName.substring(lastDotIndex).toLowerCase(Locale.ROOT);
    }

    /**
     * Converte o {@link FileTime} do sistema operacional para texto formatado.
     */
    private String formatLastModified(FileTime fileTime) {
        return DATE_FORMATTER.format(fileTime.toInstant());
    }
}