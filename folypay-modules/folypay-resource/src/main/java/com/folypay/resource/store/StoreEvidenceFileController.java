package com.folypay.resource.store;

import com.folypay.common.core.domain.R;
import com.folypay.resource.api.domain.store.RemoteStoreEvidenceFile;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** 手机公开影像专用入口，不使用客户 @SaCheckLogin 或 system:oss 权限。 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/store/upload/files")
public class StoreEvidenceFileController {
    private static final String SESSION_HEADER = "X-Store-Upload-Session";
    private final StoreEvidenceFileService fileService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public R<RemoteStoreEvidenceFile> upload(@RequestHeader(SESSION_HEADER) String uploadSession,
                                              @RequestParam String mallOrderNo,
                                              @RequestParam String evidenceType,
                                              @RequestPart("file") MultipartFile file) {
        return R.ok(fileService.upload(file, uploadSession, mallOrderNo, evidenceType));
    }

    @GetMapping("/url")
    public R<String> temporaryUrl(@RequestHeader(SESSION_HEADER) String uploadSession,
                                  @RequestParam String mallOrderNo,
                                  @RequestParam String resourceRef) {
        return R.ok(fileService.createTemporaryUrl(uploadSession, mallOrderNo, resourceRef));
    }
}
