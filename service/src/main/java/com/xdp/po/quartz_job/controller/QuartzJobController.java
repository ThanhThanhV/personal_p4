/*
package com.xdp.po.quartz_job.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.job.repo.JobExecutionLogRepo;
import com.xdp.po.quartz_job.service.core.QuartzJobService;
import com.xdp.po.utils.ApplicationPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;

@RestController
@RequestMapping("/quartz-jobs")
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@RequiredArgsConstructor
@Tag(name = "QuartzJobController", description = "Quartz Job Controller")
public class QuartzJobController {

    QuartzJobService quartzJobService;

    JobExecutionLogRepo repo;

    @PostMapping("/{jobCode}/run")
    @Operation(summary = "Run Job")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> runJob(
            @Parameter(description = "Id of Company")
            @RequestHeader(name = "cid", defaultValue = "0") Long cid,

            @Parameter(description = "Id of User")
            @RequestHeader(name = "uid", defaultValue = "system") String uid,

            @Parameter(description = "Path Variable JobCode")
            @PathVariable String jobCode
    ) {
        try {
            quartzJobService.runNow(jobCode, cid, uid);
            return ResponseUtils.handlerSuccess();
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/{jobCode}/pause")
    @Operation(summary = "Pause Job")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> pauseJob(
            @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @PathVariable String jobCode
    ) {
        try {
            quartzJobService.pause(jobCode);
            return ResponseUtils.handlerSuccess();
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/{jobCode}/resume")
    @Operation(summary = "Resume Job")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> resumeJob(
            @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @PathVariable String jobCode
    ) {
        try {
            quartzJobService.resume(jobCode);
            return ResponseUtils.handlerSuccess();
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/get-logs")
    @Operation(summary = "Get Logs")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getLogs(
            @Parameter(description = "Id of Company")
            @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User")
            @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @RequestParam(required = false) String jobCode,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            Instant fromDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            Instant toDate,
            Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(repo.search(cid, jobCode, status, fromDate, toDate, pageable));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

}*/
