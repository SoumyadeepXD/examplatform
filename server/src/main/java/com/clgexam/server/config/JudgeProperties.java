package com.clgexam.server.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.judge")
public class JudgeProperties {

    private String dockerBinary = "docker";
    private String javaImage = "eclipse-temurin:21-jdk";
    private String cpus = "1";
    private int pidsLimit = 64;
    private int compileTimeoutSeconds = 15;
    private int defaultTimeLimitMs = 2000;
    private int defaultMemoryLimitMb = 256;
    private int maxOutputBytes = 1024 * 1024;

    public String getDockerBinary() {
        return dockerBinary;
    }

    public void setDockerBinary(String dockerBinary) {
        this.dockerBinary = dockerBinary;
    }

    public String getJavaImage() {
        return javaImage;
    }

    public void setJavaImage(String javaImage) {
        this.javaImage = javaImage;
    }

    public String getCpus() {
        return cpus;
    }

    public void setCpus(String cpus) {
        this.cpus = cpus;
    }

    public int getPidsLimit() {
        return pidsLimit;
    }

    public void setPidsLimit(int pidsLimit) {
        this.pidsLimit = pidsLimit;
    }

    public int getCompileTimeoutSeconds() {
        return compileTimeoutSeconds;
    }

    public void setCompileTimeoutSeconds(int compileTimeoutSeconds) {
        this.compileTimeoutSeconds = compileTimeoutSeconds;
    }

    public int getDefaultTimeLimitMs() {
        return defaultTimeLimitMs;
    }

    public void setDefaultTimeLimitMs(int defaultTimeLimitMs) {
        this.defaultTimeLimitMs = defaultTimeLimitMs;
    }

    public int getDefaultMemoryLimitMb() {
        return defaultMemoryLimitMb;
    }

    public void setDefaultMemoryLimitMb(int defaultMemoryLimitMb) {
        this.defaultMemoryLimitMb = defaultMemoryLimitMb;
    }

    public int getMaxOutputBytes() {
        return maxOutputBytes;
    }

    public void setMaxOutputBytes(int maxOutputBytes) {
        this.maxOutputBytes = maxOutputBytes;
    }
}
