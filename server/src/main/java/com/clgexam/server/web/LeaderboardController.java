package com.clgexam.server.web;

import com.clgexam.common.dto.LeaderboardRow;
import com.clgexam.server.service.LeaderboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/exam")
public class LeaderboardController {

    private final LeaderboardService leaderboardService;

    public LeaderboardController(LeaderboardService leaderboardService) {
        this.leaderboardService = leaderboardService;
    }

    @GetMapping("/{examId}/leaderboard")
    public List<LeaderboardRow> getLeaderboard(@PathVariable Long examId) {
        return leaderboardService.getLeaderboard(examId);
    }
}
