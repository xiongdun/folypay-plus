package com.folypay.resource.evidence;

import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 订单影像短期授权内容入口：匿名路径下仅按授权 key 回显解密影像，不暴露密文对象地址。 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/order-evidence/files")
public class OrderEvidenceFileController {

    private final OrderEvidenceFileService fileService;

    @GetMapping("/content")
    public ResponseEntity<byte[]> content(@RequestParam String mallOrderNo, @RequestParam String key) {
        OrderEvidenceFileService.OrderEvidenceContent content = fileService.readAuthorizedContent(mallOrderNo, key);
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(content.contentType()))
            .cacheControl(CacheControl.noStore())
            .header(HttpHeaders.PRAGMA, "no-cache")
            .header("X-Content-Type-Options", "nosniff")
            .body(content.content());
    }
}
