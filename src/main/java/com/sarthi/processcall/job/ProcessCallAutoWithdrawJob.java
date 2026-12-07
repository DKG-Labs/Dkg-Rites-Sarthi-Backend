package com.sarthi.processcall.job;

import com.sarthi.processcall.service.ProcessCallAutoWithdrawService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Daily 00:30 IST: withdraw ERC EP / Rail Pad RPP calls raised > 3 days ago and not under inspection. */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProcessCallAutoWithdrawJob {

    private final ProcessCallAutoWithdrawService service;

    @Scheduled(cron = "0 30 0 * * *", zone = "Asia/Kolkata")
    public void run() {
        try {
            service.runDaily();
        } catch (Exception e) {
            log.error("Process call auto-withdraw job failed: {}", e.getMessage(), e);
        }
    }
}
