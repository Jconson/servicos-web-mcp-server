package br.edu.ifpr.mcp_server.services.files;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Testes unitários para a classe {@link FileInfoService}.
 * <p>
 * Cobre todos os cenários de retorno e exceções: leitura de arquivo válido,
 * extração de extensões, formatação de tamanhos (B, KB, MB, GB) e validação
 * de entradas inválidas (nulo, inexistente e diretório).
 * </p>
 */
class FileInfoServiceTest {

   private FileInfoService service;

   // Diretório temporário gerenciado automaticamente pelo JUnit 5 (apagado após o teste)
   @TempDir
   Path tempDir;

   @BeforeEach
   void setUp() {
      service = new FileInfoService();
   }

   @Test
   @DisplayName("Deve retornar metadados completos de um arquivo válido")
   void shouldReturnFileInfoForValidFile() throws IOException {
      // Arrange: cria um arquivo de texto temporário com conteúdo conhecido
      Path testFile = tempDir.resolve("documento.TXT");
      String content = "Conteúdo de teste para a ferramenta FileInfoTool.";
      Files.writeString(testFile, content, StandardCharsets.UTF_8);

      // Act: executa o serviço
      FileInfo info = service.getFileInfo(testFile);

      // Assert: valida todos os campos retornados
      assertNotNull(info);
      assertEquals("documento.TXT", info.fileName());
      assertEquals(testFile.toAbsolutePath().normalize().toString(), info.absolutePath());
      assertEquals(Files.size(testFile), info.sizeInBytes());
      assertTrue(info.formattedSize().endsWith(" B"));
      assertEquals(".txt", info.extension());
      assertNotNull(info.lastModified());
      assertTrue(info.readable());
      assertTrue(info.writable());
   }

   @Test
   @DisplayName("Deve extrair corretamente extensões comuns, sem extensão e arquivos ocultos")
   void shouldExtractExtensionCorrectly() {
      assertEquals(".pdf", service.extractExtension("relatorio.PDF"));
      assertEquals(".gz", service.extractExtension("backup.tar.gz"));
      assertEquals("Sem extensão", service.extractExtension("README"));
      assertEquals("Sem extensão", service.extractExtension(".gitignore"));
      assertEquals("Sem extensão", service.extractExtension("arquivo."));
   }

   @Test
   @DisplayName("Deve formatar tamanhos em B, KB, MB e GB corretamente")
   void shouldFormatFileSizesCorrectly() {
      assertEquals("0 B", service.formatSize(0));
      assertEquals("512 B", service.formatSize(512));
      assertEquals("1.00 KB", service.formatSize(1024));
      assertEquals("1.50 KB", service.formatSize(1536));
      assertEquals("1.00 MB", service.formatSize(1024L * 1024L));
      assertEquals("1.00 GB", service.formatSize(1024L * 1024L * 1024L));
   }

   @Test
   @DisplayName("Deve lançar exceção ao tentar formatar tamanho negativo")
   void shouldThrowExceptionForNegativeSize() {
      IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> service.formatSize(-1)
      );
      assertTrue(ex.getMessage().contains("negativo"));
   }

   @Test
   @DisplayName("Deve lançar exceção quando o caminho for nulo")
   void shouldThrowExceptionWhenPathIsNull() {
      IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> service.getFileInfo(null)
      );
      assertTrue(ex.getMessage().contains("nulo"));
   }

   @Test
   @DisplayName("Deve lançar exceção quando o arquivo não existir")
   void shouldThrowExceptionWhenFileDoesNotExist() {
      Path missingFile = tempDir.resolve("nao-existe.txt");

      IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> service.getFileInfo(missingFile)
      );
      assertTrue(ex.getMessage().contains("não encontrado"));
   }

   @Test
   @DisplayName("Deve lançar exceção quando o caminho informado for um diretório")
   void shouldThrowExceptionWhenPathIsDirectory() {
      IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> service.getFileInfo(tempDir)
      );
      assertTrue(ex.getMessage().contains("diretório"));
   }
}