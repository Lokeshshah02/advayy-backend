package com.advayy.backend.service;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.data.mongodb.gridfs.GridFsTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FileStorageServiceTest {

    @Mock
    private GridFsTemplate gridFsTemplate;

    @InjectMocks
    private FileStorageService fileStorageService;

    @Test
    void rejectsUnsupportedImageTypesWithoutStoringThem() {
        MultipartFile file = new MockMultipartFile(
                "file",
                "document.txt",
                "text/plain",
                "not an image".getBytes()
        );

        assertThrows(IllegalArgumentException.class, () -> fileStorageService.storeImage(file));
        verify(gridFsTemplate, never()).store(
                any(InputStream.class),
                anyString(),
                anyString(),
                any(Document.class)
        );
    }

    @Test
    void rejectsImagesWhoseContentDoesNotMatchTheDeclaredType() {
        MultipartFile file = new MockMultipartFile(
                "file",
                "image.jpg",
                "image/jpeg",
                new byte[] { 0x01, 0x02, 0x03 }
        );

        assertThrows(IllegalArgumentException.class, () -> fileStorageService.storeImage(file));
        verify(gridFsTemplate, never()).store(
                any(InputStream.class),
                anyString(),
                anyString(),
                any(Document.class)
        );
    }

    @Test
    void storesValidJpegContentInGridFs() {
        ObjectId expectedId = new ObjectId("507f1f77bcf86cd799439011");
        MultipartFile file = new MockMultipartFile(
                "file",
                "image.jpg",
                "image/jpeg",
                new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF }
        );
        when(gridFsTemplate.store(
                any(InputStream.class),
                anyString(),
                eq("image/jpeg"),
                any(Document.class)
        )).thenReturn(expectedId);

        String storedId = fileStorageService.storeImage(file);

        assertEquals(expectedId.toHexString(), storedId);
        verify(gridFsTemplate).store(
                any(InputStream.class),
                anyString(),
                eq("image/jpeg"),
                any(Document.class)
        );
    }

    @Test
    void rejectsFilesLargerThanTheUploadLimitBeforeReadingThem() throws Exception {
        MultipartFile file = org.mockito.Mockito.mock(MultipartFile.class);
        when(file.isEmpty()).thenReturn(false);
        when(file.getSize()).thenReturn(10L * 1024 * 1024 + 1);

        assertThrows(IllegalArgumentException.class, () -> fileStorageService.storeImage(file));
        verify(file, never()).getBytes();
        verify(gridFsTemplate, never()).store(
                any(InputStream.class),
                anyString(),
                anyString(),
                any(Document.class)
        );
    }
}
