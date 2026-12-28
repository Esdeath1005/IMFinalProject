package com.sportmap.postcard;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.UUID;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import com.sportmap.common.ApiException;

/**
 * 存明信片照片。不放在 uploads/，因為那個資料夾不用登入就能下載。
 * 每張照片都重新存成 JPG：可以確認真的是圖片，也會去掉 EXIF（裡面有精確位置）。App 要先把照片轉正再上傳。
 *
 * Stores postcard photos, outside uploads/ because that folder is public. Every photo is re-saved as a JPG, which
 * proves it is an image and drops the EXIF data with its exact position. The app must rotate photos before uploading.
 */
@Component
class PostcardPhotos {

    static final int MAX_SIDE = 1600;                    // 長邊上限（像素）/ Longest side kept, in pixels
    private static final long MAX_PIXELS = 50_000_000;   // 超過就不解碼，避免吃光記憶體 / Not decoded above this, to protect memory
    private static final Logger log = LoggerFactory.getLogger(PostcardPhotos.class);

    private final Path dir;

    PostcardPhotos(@Value("${app.postcard-photo-dir:postcard-photos}") String dir) {
        this.dir = Path.of(dir).toAbsolutePath().normalize();
    }

    /** 存檔並回傳檔名 / Saves the photo and returns its file name */
    String save(MultipartFile photo) {
        if (photo == null || photo.isEmpty()) {
            throw ApiException.badRequest("PHOTO_REQUIRED", "請先拍一張照片");
        }
        BufferedImage image = shrink(decode(photo));
        String name = UUID.randomUUID() + ".jpg";
        try {
            Files.createDirectories(dir);
            if (!ImageIO.write(image, "jpg", dir.resolve(name).toFile())) {
                throw new IOException("no JPG writer");
            }
        } catch (IOException e) {
            log.warn("明信片照片存檔失敗 / Could not save a postcard photo", e);
            delete(name);
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "UPLOAD_FAILED", "照片上傳失敗，請再試一次");
        }
        return name;
    }

    byte[] read(String name) {
        try {
            return Files.readAllBytes(dir.resolve(name));
        } catch (IOException e) {
            log.warn("讀不到明信片照片 / Missing postcard photo {}", name);
            throw ApiException.notFound("PHOTO_NOT_FOUND", "找不到這張照片");
        }
    }

    void delete(String name) {
        try {
            Files.deleteIfExists(dir.resolve(name));
        } catch (IOException e) {
            log.warn("明信片照片刪不掉 / Could not delete postcard photo {}", name);
        }
    }

    private static BufferedImage decode(MultipartFile photo) {
        try (ImageInputStream in = ImageIO.createImageInputStream(photo.getInputStream())) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (readers.hasNext()) {
                ImageReader reader = readers.next();
                try {
                    String format = reader.getFormatName();
                    if (format.equalsIgnoreCase("jpeg") || format.equalsIgnoreCase("png")) {
                        reader.setInput(in, true, true);
                        if ((long) reader.getWidth(0) * reader.getHeight(0) <= MAX_PIXELS) {
                            return reader.read(0);
                        }
                    }
                } finally {
                    reader.dispose();
                }
            }
        } catch (IOException | RuntimeException e) {
            // 壞掉的檔案會丟出各種例外，一律當成不是照片 / Broken files throw all sorts of errors; treat them as not a photo
            log.info("無法讀取上傳的照片 / Unreadable photo: {}", e.toString());
        }
        throw ApiException.badRequest("PHOTO_INVALID", "照片讀不出來，只支援 JPG、PNG");
    }

    // 縮到長邊 1600，並畫在白底上（JPG 沒有透明）/ Shrink to 1,600 px and draw on white, since a JPG has no transparency
    private static BufferedImage shrink(BufferedImage source) {
        double scale = Math.min(1, (double) MAX_SIDE / Math.max(source.getWidth(), source.getHeight()));
        int width = Math.max(1, (int) Math.round(source.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(source.getHeight() * scale));
        BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(source, 0, 0, width, height, Color.WHITE, null);
        g.dispose();
        return out;
    }
}
