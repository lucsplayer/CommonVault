package com.commonvault.commonvault;

import javafx.geometry.Rectangle2D;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

// utilitário para salvar, recortar e aplicar fotos de perfil nos avatares
public final class FotoPerfilUtil {

    private static final String DIRETORIO_FOTOS = "fotos_perfil";

    private FotoPerfilUtil() {
    }

    // copia a foto selecionada para a pasta local com um nome único e retorna o caminho
    public static String salvarFotoLocal(File arquivoOrigem) throws IOException {
        if (arquivoOrigem == null || !arquivoOrigem.exists()) {
            return null;
        }

        Path pastaDestino = Paths.get(DIRETORIO_FOTOS);
        if (!Files.exists(pastaDestino)) {
            Files.createDirectories(pastaDestino);
        }

        String nomeOriginal = arquivoOrigem.getName();
        String extensao = "";
        int indicePonto = nomeOriginal.lastIndexOf('.');
        if (indicePonto >= 0) {
            extensao = nomeOriginal.substring(indicePonto);
        }

        String nomeArquivoDestino = UUID.randomUUID() + extensao;
        Path caminhoDestino = pastaDestino.resolve(nomeArquivoDestino);
        Files.copy(arquivoOrigem.toPath(), caminhoDestino, StandardCopyOption.REPLACE_EXISTING);

        return DIRETORIO_FOTOS + "/" + nomeArquivoDestino;
    }

    // exibe a imagem recortada proporcionalmente pelo centro com bordas arredondadas
    public static void aplicarAvatarArredondado(ImageView imageView, Image imagem, double raioBorda) {
        if (imageView == null || imagem == null) {
            return;
        }

        double largura = imageView.getFitWidth() > 0 ? imageView.getFitWidth() : 56.0;
        double altura = imageView.getFitHeight() > 0 ? imageView.getFitHeight() : 56.0;

        imageView.setFitWidth(largura);
        imageView.setFitHeight(altura);
        imageView.setPreserveRatio(false);
        imageView.setImage(imagem);
        aplicarRecorteCentral(imageView, imagem, largura, altura);

        Rectangle recorte = new Rectangle(largura, altura);
        recorte.setArcWidth(raioBorda * 2.0);
        recorte.setArcHeight(raioBorda * 2.0);
        imageView.setClip(recorte);
    }

    // carrega a imagem de perfil, recorta pelo centro sem achatar e aplica recorte circular
    public static void aplicarAvatarCircular(ImageView imageView, String caminhoFoto) {
        if (imageView == null) {
            return;
        }

        double largura = imageView.getFitWidth() > 0 ? imageView.getFitWidth() : 56.0;
        double altura = imageView.getFitHeight() > 0 ? imageView.getFitHeight() : 56.0;
        double raio = Math.min(largura, altura) / 2.0;

        imageView.setFitWidth(largura);
        imageView.setFitHeight(altura);
        imageView.setPreserveRatio(false);
        imageView.setClip(new Circle(largura / 2.0, altura / 2.0, raio));

        Image imagem = carregarImagem(caminhoFoto);
        if (imagem != null) {
            imageView.setImage(imagem);
            aplicarRecorteCentral(imageView, imagem, largura, altura);
        }
    }

    // calcula e aplica o viewport centralizado para evitar distorção na imagem
    private static void aplicarRecorteCentral(ImageView imageView, Image imagem, double larguraDestino, double alturaDestino) {
        double larguraOriginal = imagem.getWidth();
        double alturaOriginal = imagem.getHeight();
        if (larguraOriginal <= 0 || alturaOriginal <= 0) {
            return;
        }

        double proporcaoDestino = larguraDestino / alturaDestino;
        double proporcaoOriginal = larguraOriginal / alturaOriginal;

        double larguraRecorte;
        double alturaRecorte;
        double x;
        double y;

        if (proporcaoOriginal > proporcaoDestino) {
            alturaRecorte = alturaOriginal;
            larguraRecorte = alturaOriginal * proporcaoDestino;
            x = (larguraOriginal - larguraRecorte) / 2.0;
            y = 0;
        } else {
            larguraRecorte = larguraOriginal;
            alturaRecorte = larguraOriginal / proporcaoDestino;
            x = 0;
            y = (alturaOriginal - alturaRecorte) / 2.0;
        }

        imageView.setViewport(new Rectangle2D(x, y, larguraRecorte, alturaRecorte));
    }

    // carrega uma Image a partir de um arquivo local ou recurso interno
    public static Image carregarImagem(String caminhoFoto) {
        if (caminhoFoto == null || caminhoFoto.isBlank()) {
            return null;
        }

        File arquivoLocal = new File(caminhoFoto);
        if (arquivoLocal.exists()) {
            return new Image(arquivoLocal.toURI().toString());
        }

        InputStream recurso = FotoPerfilUtil.class.getResourceAsStream(caminhoFoto);
        if (recurso != null) {
            return new Image(recurso);
        }

        return null;
    }
}