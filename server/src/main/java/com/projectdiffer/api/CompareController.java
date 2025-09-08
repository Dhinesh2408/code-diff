package com.projectdiffer.api;

import com.projectdiffer.model.CompareResponse;
import com.projectdiffer.service.CompareService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
public class CompareController {

    private final CompareService compareService;

    public CompareController(CompareService compareService) {
        this.compareService = compareService;
    }

    @PostMapping(value = "/compare", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CompareResponse compare(@RequestPart("left") MultipartFile left,
                                   @RequestPart("right") MultipartFile right) throws Exception {
        return compareService.compare(left, right);
    }
}


