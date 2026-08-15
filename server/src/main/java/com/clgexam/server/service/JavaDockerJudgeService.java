package com.clgexam.server.service;

import com.clgexam.common.dto.SubmissionResponse;
import com.clgexam.common.model.Verdict;
import com.clgexam.server.config.JudgeProperties;
import com.clgexam.server.domain.ProblemEntity;
import com.clgexam.server.domain.TestCaseEntity;
import com.clgexam.server.web.error.JudgeInfrastructureException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class JavaDockerJudgeService {

    private static final Logger log = LoggerFactory.getLogger(JavaDockerJudgeService.class);

    private final JudgeProperties properties;

    public JavaDockerJudgeService(JudgeProperties properties) {
        this.properties = properties;
    }

    public JudgeResult judge(String code, ProblemEntity problem, List<TestCaseEntity> testCases) {
        if (testCases.isEmpty()) {
            throw new JudgeInfrastructureException("problem has no test cases configured");
        }

        Path workDir = createWorkDir();
        try {
            Files.writeString(workDir.resolve("Main.java"), code, StandardCharsets.UTF_8);

            CompileResult compileResult = compile(workDir);
            if (compileResult.verdict() == Verdict.TLE) {
                return new JudgeResult(
                        Verdict.TLE,
                        0,
                        "Compilation exceeded judge compile timeout.",
                        List.of()
                );
            }
            if (compileResult.verdict() != Verdict.AC) {
                return new JudgeResult(
                        Verdict.CE,
                        0,
                        compileResult.stderr(),
                        List.of()
                );
            }

            return runTestCases(workDir, problem, testCases);
        } catch (IOException ex) {
            throw new JudgeInfrastructureException("judge could not prepare submission workspace", ex);
        } finally {
            deleteRecursively(workDir);
        }
    }

    private CompileResult compile(Path workDir) {
        String containerName = "clgexam-compile-" + UUID.randomUUID();
        List<String> command = new ArrayList<>();
        command.add(properties.getDockerBinary());
        command.add("run");
        command.add("-i");
        command.add("--rm");
        command.add("--name");
        command.add(containerName);
        command.add("--network=none");
        command.add("--cpus=" + properties.getCpus());
        command.add("--pids-limit=" + properties.getPidsLimit());
        command.add("-v");
        command.add(workDir.toAbsolutePath() + ":/code");
        command.add("-w");
        command.add("/code");
        command.add(properties.getJavaImage());
        command.add("javac");
        command.add("Main.java");

        ProcessResult result = runProcess(
                "compile",
                command,
                "",
                TimeUnit.SECONDS.toMillis(properties.getCompileTimeoutSeconds()),
                containerName
        );
        if (result.timedOut()) {
            return new CompileResult(Verdict.TLE, "Compilation timed out.");
        }
        if (result.exitCode() != 0) {
            return new CompileResult(Verdict.CE, trimDiagnostic(result.stderr()));
        }
        return new CompileResult(Verdict.AC, "");
    }

    private JudgeResult runTestCases(Path workDir, ProblemEntity problem, List<TestCaseEntity> testCases) {
        int timeLimitMs = problem.getTimeLimitMs() > 0
                ? problem.getTimeLimitMs()
                : properties.getDefaultTimeLimitMs();
        int memoryLimitMb = problem.getMemoryLimitMb() > 0
                ? problem.getMemoryLimitMb()
                : properties.getDefaultMemoryLimitMb();

        int passed = 0;
        Verdict finalVerdict = Verdict.AC;
        String diagnostic = "";
        List<SubmissionResponse.TestCaseResult> breakdown = new ArrayList<>();

        for (int index = 0; index < testCases.size(); index++) {
            TestCaseEntity testCase = testCases.get(index);
            CaseRunResult result = runSingleTestCase(workDir, testCase.getInput(), timeLimitMs, memoryLimitMb);
            Verdict caseVerdict = verdictForCaseRun(result, testCase.getExpectedOutput());
            boolean casePassed = caseVerdict == Verdict.AC;

            if (casePassed) {
                passed++;
            }

            breakdown.add(new SubmissionResponse.TestCaseResult(index + 1, casePassed, caseVerdict));

            if (caseVerdict == Verdict.TLE) {
                finalVerdict = Verdict.TLE;
                diagnostic = "Time limit exceeded on case " + (index + 1) + ".";
                break;
            }
            if (caseVerdict == Verdict.MLE) {
                finalVerdict = Verdict.MLE;
                diagnostic = "Memory limit exceeded on case " + (index + 1) + ".";
                break;
            }
            if (caseVerdict == Verdict.RE) {
                finalVerdict = Verdict.RE;
                diagnostic = "Runtime error on case " + (index + 1) + ".";
                break;
            }
            if (caseVerdict == Verdict.WA && finalVerdict == Verdict.AC) {
                finalVerdict = Verdict.WA;
                diagnostic = "Wrong answer.";
            }
        }

        int score = passed * 100 / testCases.size();
        if (finalVerdict == Verdict.AC) {
            diagnostic = "Accepted.";
        }

        return new JudgeResult(finalVerdict, score, diagnostic, breakdown);
    }

    private CaseRunResult runSingleTestCase(Path workDir, String input, int timeLimitMs, int memoryLimitMb) {
        String containerName = "clgexam-run-" + UUID.randomUUID();
        String memory = memoryLimitMb + "m";

        List<String> command = new ArrayList<>();
        command.add(properties.getDockerBinary());
        command.add("run");
        command.add("-i");
        command.add("--rm");
        command.add("--name");
        command.add(containerName);
        command.add("--network=none");
        command.add("--memory=" + memory);
        command.add("--memory-swap=" + memory);
        command.add("--cpus=" + properties.getCpus());
        command.add("--pids-limit=" + properties.getPidsLimit());
        command.add("-v");
        command.add(workDir.toAbsolutePath() + ":/code:ro");
        command.add("-w");
        command.add("/code");
        command.add(properties.getJavaImage());
        command.add("java");
        command.add("Main");

        ProcessResult result = runProcess("run", command, input, timeLimitMs, containerName);
        return new CaseRunResult(result.exitCode(), result.stdout(), result.timedOut());
    }

    private Verdict verdictForCaseRun(CaseRunResult runResult, String expectedOutput) {
        if (runResult.timedOut()) {
            return Verdict.TLE;
        }
        if (isOomExit(runResult.exitCode())) {
            return Verdict.MLE;
        }
        if (runResult.exitCode() != 0) {
            return Verdict.RE;
        }
        if (!stripTrailingWhitespace(runResult.stdout()).equals(stripTrailingWhitespace(expectedOutput))) {
            return Verdict.WA;
        }
        return Verdict.AC;
    }

    private ProcessResult runProcess(
            String phase,
            List<String> command,
            String stdin,
            long timeoutMillis,
            String containerName
    ) {
        log.debug(
                "Judge docker {} starting: command=\"{}\", timeoutMillis={}, containerName={}",
                phase,
                formatCommand(command),
                timeoutMillis,
                containerName
        );

        Process process;
        try {
            process = new ProcessBuilder(command).start();
        } catch (IOException ex) {
            log.error(
                    "Judge docker {} failed to start: command=\"{}\", containerName={}",
                    phase,
                    formatCommand(command),
                    containerName,
                    ex
            );
            throw new JudgeInfrastructureException("could not start docker process", ex);
        }

        CompletableFuture<String> stdout = CompletableFuture.supplyAsync(() -> readStream(process.getInputStream()));
        CompletableFuture<String> stderr = CompletableFuture.supplyAsync(() -> readStream(process.getErrorStream()));

        try {
            try (var processInput = process.getOutputStream()) {
                processInput.write(stdin.getBytes(StandardCharsets.UTF_8));
            } catch (IOException ex) {
                // The submitted program may exit before consuming stdin; keep judging from exit code/output.
            }

            boolean finished = process.waitFor(timeoutMillis, TimeUnit.MILLISECONDS);
            if (!finished) {
                killContainer(containerName);
                process.destroyForcibly();
                process.waitFor(2, TimeUnit.SECONDS);
                ProcessResult result = new ProcessResult(
                        safeExitCode(process),
                        joinOutput(stdout),
                        joinOutput(stderr),
                        true
                );
                logProcessResult(phase, command, containerName, result);
                return result;
            }

            ProcessResult result = new ProcessResult(
                    process.exitValue(),
                    joinOutput(stdout),
                    joinOutput(stderr),
                    false
            );
            logProcessResult(phase, command, containerName, result);
            return result;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            killContainer(containerName);
            process.destroyForcibly();
            log.error(
                    "Judge docker {} interrupted: command=\"{}\", containerName={}",
                    phase,
                    formatCommand(command),
                    containerName,
                    ex
            );
            throw new JudgeInfrastructureException("judge process was interrupted", ex);
        }
    }

    private void logProcessResult(
            String phase,
            List<String> command,
            String containerName,
            ProcessResult result
    ) {
        log.debug(
                "Judge docker {} completed: command=\"{}\", containerName={}, exitCode={}, timedOut={}, stdout=\"{}\", stderr=\"{}\"",
                phase,
                formatCommand(command),
                containerName,
                result.exitCode(),
                result.timedOut(),
                result.stdout(),
                result.stderr()
        );

        if (result.timedOut()) {
            log.warn(
                    "Judge docker {} timed out: command=\"{}\", containerName={}, exitCode={}, stdout=\"{}\", stderr=\"{}\"",
                    phase,
                    formatCommand(command),
                    containerName,
                    result.exitCode(),
                    result.stdout(),
                    result.stderr()
            );
        } else if (result.exitCode() != 0) {
            log.warn(
                    "Judge docker {} exited non-zero: command=\"{}\", containerName={}, exitCode={}, stdout=\"{}\", stderr=\"{}\"",
                    phase,
                    formatCommand(command),
                    containerName,
                    result.exitCode(),
                    result.stdout(),
                    result.stderr()
            );
        }
    }

    private String formatCommand(List<String> command) {
        return String.join(" ", command);
    }

    private void killContainer(String containerName) {
        try {
            Process killProcess = new ProcessBuilder(
                    properties.getDockerBinary(),
                    "kill",
                    containerName
            ).start();
            killProcess.waitFor(2, TimeUnit.SECONDS);
            killProcess.destroyForcibly();
        } catch (IOException ex) {
            // Best-effort cleanup; the primary timeout verdict has already been decided.
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    private String readStream(InputStream stream) {
        try (InputStream input = stream; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            boolean truncated = false;
            int read;
            while ((read = input.read(buffer)) != -1) {
                int remaining = properties.getMaxOutputBytes() - output.size();
                if (remaining > 0) {
                    output.write(buffer, 0, Math.min(read, remaining));
                    truncated = read > remaining;
                } else {
                    truncated = true;
                }
            }
            String text = output.toString(StandardCharsets.UTF_8);
            return truncated ? text + "\n[output truncated]" : text;
        } catch (IOException ex) {
            return "";
        }
    }

    private String joinOutput(CompletableFuture<String> output) {
        try {
            return output.get(1, TimeUnit.SECONDS);
        } catch (Exception ex) {
            return "";
        }
    }

    private Path createWorkDir() {
        try {
            return Files.createTempDirectory("clgexam-judge-");
        } catch (IOException ex) {
            throw new JudgeInfrastructureException("could not create judge workspace", ex);
        }
    }

    private void deleteRecursively(Path path) {
        if (path == null || !Files.exists(path)) {
            return;
        }
        try (var paths = Files.walk(path)) {
            paths.sorted(Comparator.reverseOrder()).forEach(file -> {
                try {
                    Files.deleteIfExists(file);
                } catch (IOException ex) {
                    // Temporary judge workspaces are best-effort cleanup.
                }
            });
        } catch (IOException ex) {
            // Temporary judge workspaces are best-effort cleanup.
        }
    }

    private boolean isOomExit(int exitCode) {
        return exitCode == 137 || exitCode == 137 + 128;
    }

    private int safeExitCode(Process process) {
        try {
            return process.exitValue();
        } catch (IllegalThreadStateException ex) {
            return -1;
        }
    }

    private String stripTrailingWhitespace(String value) {
        int end = value.length();
        while (end > 0 && Character.isWhitespace(value.charAt(end - 1))) {
            end--;
        }
        return value.substring(0, end);
    }

    private String trimDiagnostic(String diagnostic) {
        String trimmed = diagnostic == null ? "" : diagnostic.strip();
        if (trimmed.length() > 4000) {
            return trimmed.substring(0, 4000) + "\n[diagnostic truncated]";
        }
        return trimmed;
    }

    public record JudgeResult(
            Verdict verdict,
            int score,
            String diagnostic,
            List<SubmissionResponse.TestCaseResult> testCases
    ) {
    }

    private record CompileResult(Verdict verdict, String stderr) {
    }

    private record CaseRunResult(int exitCode, String stdout, boolean timedOut) {
    }

    private record ProcessResult(int exitCode, String stdout, String stderr, boolean timedOut) {
    }
}
