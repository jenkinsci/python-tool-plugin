package io.jenkins.plugins.python;

import hudson.EnvVars;
import hudson.Functions;
import hudson.model.Result;
import org.jenkinsci.plugins.workflow.cps.CpsFlowDefinition;
import org.jenkinsci.plugins.workflow.job.WorkflowJob;
import org.jenkinsci.plugins.workflow.job.WorkflowRun;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@WithJenkins
class WithPythonStepTest {

    @Test
    void testWithPythonWithConfiguredTool(JenkinsRule jenkins) throws Exception {
        File dummyHome = jenkins.createTmpDir();
        new File(dummyHome, "bin").mkdirs();

        PythonInstallation tool = new PythonInstallation("MockPython", dummyHome.getAbsolutePath(), Collections.emptyList());
        jenkins.jenkins.getDescriptorByType(PythonInstallation.DescriptorImpl.class).setInstallations(tool);

        WorkflowJob job = jenkins.createProject(WorkflowJob.class, "test-with-python");
        job.setDefinition(new CpsFlowDefinition(
                "node {\n" +
                "    withPython(tool: 'MockPython') {\n" +
                "        echo 'ENV_PYTHONHOME=' + env.PYTHONHOME\n" +
                "        echo 'ENV_PATH=' + env.PATH\n" +
                "    }\n" +
                "}", true));

        WorkflowRun build = jenkins.buildAndAssertStatus(Result.SUCCESS, job);
        assertNotNull(build);
        jenkins.assertLogContains("ENV_PYTHONHOME=" + dummyHome.getAbsolutePath(), build);
        String home = dummyHome.getAbsolutePath();
        String pythonPath = File.separatorChar == '\\' ? home + ";" + home + "\\Scripts" : home + "/bin";
        jenkins.assertLogContains("ENV_PATH=" + pythonPath + File.pathSeparator, build);
        jenkins.assertLogContains("[withPython] Injected Python environment for MockPython", build);
    }

    @Test
    void testWithPythonCustomHome(JenkinsRule jenkins) throws Exception {
        File customDir = jenkins.createTmpDir();

        WorkflowJob job = jenkins.createProject(WorkflowJob.class, "test-custom-home");
        job.setDefinition(new CpsFlowDefinition(
                "node {\n" +
                "    withPython(home: '" + customDir.getAbsolutePath().replace("\\", "/") + "') {\n" +
                "        echo 'CUSTOM_HOME=' + env.PYTHONHOME\n" +
                "    }\n" +
                "}", true));

        WorkflowRun build = jenkins.buildAndAssertStatus(Result.SUCCESS, job);
        assertNotNull(build);
        jenkins.assertLogContains("CUSTOM_HOME=" + customDir.getAbsolutePath().replace("\\", "/"), build);
        jenkins.assertLogContains("[withPython] Using pre-configured Python home", build);
    }

    @Test
    void testWithPythonCudaEnvironment(JenkinsRule jenkins) throws Exception {
        File dummyHome = jenkins.createTmpDir();
        new File(dummyHome, "bin").mkdirs();

        PythonInstallation tool = new PythonInstallation("MockToolForCuda", dummyHome.getAbsolutePath(), Collections.emptyList());
        jenkins.jenkins.getDescriptorByType(PythonInstallation.DescriptorImpl.class).setInstallations(tool);

        File dummyCuda = jenkins.createTmpDir();

        WorkflowJob job = jenkins.createProject(WorkflowJob.class, "test-cuda");
        job.setDefinition(new CpsFlowDefinition(
                "node {\n" +
                "    withPython(tool: 'MockToolForCuda', cuda: true, cudaHome: '" + dummyCuda.getAbsolutePath().replace("\\", "/") + "') {\n" +
                "        echo 'CUDA_HOME_IS=' + env.CUDA_HOME\n" +
                "        echo 'CUDA_AVAIL=' + env.CUDA_AVAILABLE\n" +
                "    }\n" +
                "}", true));

        WorkflowRun build = jenkins.buildAndAssertStatus(Result.SUCCESS, job);
        assertNotNull(build);
        jenkins.assertLogContains("CUDA_HOME_IS=" + dummyCuda.getAbsolutePath().replace("\\", "/"), build);
        jenkins.assertLogContains("CUDA_AVAIL=1", build);
    }

    @Test
    void testWithPythonVirtualenv(JenkinsRule jenkins) throws Exception {
        File dummyHome = jenkins.createTmpDir();
        new File(dummyHome, "bin").mkdirs();

        PythonInstallation tool = new PythonInstallation("MockToolForVenv", dummyHome.getAbsolutePath(), Collections.emptyList());
        jenkins.jenkins.getDescriptorByType(PythonInstallation.DescriptorImpl.class).setInstallations(tool);

        WorkflowJob job = jenkins.createProject(WorkflowJob.class, "test-venv");
        job.setDefinition(new CpsFlowDefinition(
                "node {\n" +
                "    writeFile file: 'my-venv/pyvenv.cfg', text: 'home = /mock\\nversion = 3.12.0\\n'\n" +
                "    withPython(tool: 'MockToolForVenv', venv: 'my-venv') {\n" +
                "        echo 'VENV_DIR=' + env.VIRTUAL_ENV\n" +
                "        echo 'VENV_PYTHONHOME=' + (env.PYTHONHOME ?: 'UNSET')\n" +
                "    }\n" +
                "}", true));

        WorkflowRun build = jenkins.buildAndAssertStatus(Result.SUCCESS, job);
        assertNotNull(build);
        jenkins.assertLogContains("VENV_DIR=", build);
        jenkins.assertLogContains("VENV_PYTHONHOME=UNSET", build);
        jenkins.assertLogContains("[withPython] Activated virtual environment", build);
    }

    @Test
    void testWithPythonVirtualenvExecution(JenkinsRule jenkins) throws Exception {
        File dummyHome = jenkins.createTmpDir();
        new File(dummyHome, "bin").mkdirs();

        PythonInstallation tool = new PythonInstallation("MockToolForWithVenv", dummyHome.getAbsolutePath(), Collections.emptyList());
        jenkins.jenkins.getDescriptorByType(PythonInstallation.DescriptorImpl.class).setInstallations(tool);

        WorkflowJob job = jenkins.createProject(WorkflowJob.class, "test-with-python-virtualenv-execution");
        job.setDefinition(new CpsFlowDefinition(
                "node {\n" +
                "    writeFile file: '.venv/pyvenv.cfg', text: 'home = /mock\\nversion = 3.12.0\\n'\n" +
                "    withPython(tool: 'MockToolForWithVenv', venv: '.venv') {\n" +
                "        echo 'WITH_VENV_TARGET=' + env.VIRTUAL_ENV\n" +
                "        echo 'WITH_VENV_PYTHONHOME=' + (env.PYTHONHOME ?: 'UNSET')\n" +
                "    }\n" +
                "}", true));

        WorkflowRun build = jenkins.buildAndAssertStatus(Result.SUCCESS, job);
        assertNotNull(build);
        jenkins.assertLogContains("WITH_VENV_TARGET=", build);
        jenkins.assertLogContains("WITH_VENV_PYTHONHOME=UNSET", build);
        jenkins.assertLogContains("[withPython] Activated virtual environment", build);
    }

    @Test
    void testWithPythonUvEnvironment(JenkinsRule jenkins) throws Exception {
        File dummyHome = jenkins.createTmpDir();
        File binDir = new File(dummyHome, "bin");
        binDir.mkdirs();
        new File(binDir, "uv").createNewFile();
        File scriptsDir = new File(dummyHome, "Scripts");
        scriptsDir.mkdirs();
        new File(scriptsDir, "uv.exe").createNewFile();

        PythonInstallation tool = new PythonInstallation("MockToolWithUv", dummyHome.getAbsolutePath(), Collections.emptyList());
        jenkins.jenkins.getDescriptorByType(PythonInstallation.DescriptorImpl.class).setInstallations(tool);

        WorkflowJob job = jenkins.createProject(WorkflowJob.class, "test-with-python-uv");
        job.setDefinition(new CpsFlowDefinition(
                "node {\n" +
                "    withPython(tool: 'MockToolWithUv', uv: true, uvCacheDir: '.uv-cache') {\n" +
                "        echo 'UV_PYTHON_IS=' + env.UV_PYTHON\n" +
                "        echo 'UV_CACHE_DIR_IS=' + env.UV_CACHE_DIR\n" +
                "    }\n" +
                "}", true));

        WorkflowRun build = jenkins.buildAndAssertStatus(Result.SUCCESS, job);
        assertNotNull(build);
        jenkins.assertLogContains("[withPython] Configured Astral uv environment", build);
        jenkins.assertLogContains("UV_PYTHON_IS=", build);
        jenkins.assertLogContains("UV_CACHE_DIR_IS=", build);
        jenkins.assertLogContains(".uv-cache", build);
    }

    @Test
    void testWithPythonUvAndVirtualenv(JenkinsRule jenkins) throws Exception {
        File dummyHome = jenkins.createTmpDir();
        File binDir = new File(dummyHome, "bin");
        binDir.mkdirs();
        new File(binDir, "uv").createNewFile();
        File scriptsDir = new File(dummyHome, "Scripts");
        scriptsDir.mkdirs();
        new File(scriptsDir, "uv.exe").createNewFile();

        PythonInstallation tool = new PythonInstallation("MockToolUvVenv", dummyHome.getAbsolutePath(), Collections.emptyList());
        jenkins.jenkins.getDescriptorByType(PythonInstallation.DescriptorImpl.class).setInstallations(tool);

        WorkflowJob job = jenkins.createProject(WorkflowJob.class, "test-with-python-uv-venv");
        job.setDefinition(new CpsFlowDefinition(
                "node {\n" +
                "    writeFile file: '.venv-uv/pyvenv.cfg', text: 'home = /mock\\nversion = 3.12.0\\n'\n" +
                "    withPython(tool: 'MockToolUvVenv', venv: '.venv-uv', uv: true) {\n" +
                "        echo 'UV_VENV_DIR=' + env.VIRTUAL_ENV\n" +
                "        echo 'UV_VENV_PYTHON=' + env.UV_PYTHON\n" +
                "    }\n" +
                "}", true));

        WorkflowRun build = jenkins.buildAndAssertStatus(Result.SUCCESS, job);
        assertNotNull(build);
        jenkins.assertLogContains("[withPython] Configured Astral uv environment", build);
        jenkins.assertLogContains("[withPython] Activated virtual environment", build);
        jenkins.assertLogContains(".venv-uv", build);
    }

    @Test
    void testDeclarativeToolsPreservesAgentPath(JenkinsRule jenkins) throws Exception {
        File dummyHome = jenkins.createTmpDir();
        new File(dummyHome, "bin").mkdirs();

        PythonInstallation tool = new PythonInstallation("DeclarativePython", dummyHome.getAbsolutePath(), Collections.emptyList());
        jenkins.jenkins.getDescriptorByType(PythonInstallation.DescriptorImpl.class).setInstallations(tool);

        String shellStep = Functions.isWindows()
                ? "bat '@echo DECL_SHELL_OK'"
                : "sh 'echo DECL_SHELL_OK'";

        WorkflowJob job = jenkins.createProject(WorkflowJob.class, "test-declarative-tools-path");
        job.setDefinition(new CpsFlowDefinition(
                "pipeline {\n" +
                "    agent any\n" +
                "    stages {\n" +
                "        stage('Declarative Python Tool') {\n" +
                "            tools {\n" +
                "                python 'DeclarativePython'\n" +
                "            }\n" +
                "            steps {\n" +
                "                script {\n" +
                "                    echo 'DECL_PYTHONHOME=' + env.PYTHONHOME\n" +
                "                    echo 'DECL_PATH=' + env.PATH\n" +
                "                }\n" +
                "                " + shellStep + "\n" +
                "            }\n" +
                "        }\n" +
                "    }\n" +
                "}", true));

        WorkflowRun build = jenkins.buildAndAssertStatus(Result.SUCCESS, job);
        assertNotNull(build);

        String home = dummyHome.getAbsolutePath();
        String pythonPath = File.separatorChar == '\\' ? home + ";" + home + "\\Scripts" : home + "/bin";
        String log = JenkinsRule.getLog(build);

        jenkins.assertLogContains("DECL_PYTHONHOME=" + home, build);
        jenkins.assertLogContains("DECL_PATH=" + pythonPath + File.pathSeparator, build);
        jenkins.assertLogContains("DECL_SHELL_OK", build);

        // Verify the agent PATH after the Python prefix is non-empty
        int idx = log.indexOf("DECL_PATH=");
        assertTrue(idx >= 0, "Expected DECL_PATH line in build log");
        int lineEnd = log.indexOf('\n', idx);
        String declPathLine = (lineEnd > idx ? log.substring(idx, lineEnd) : log.substring(idx)).trim();
        String declPathValue = declPathLine.substring("DECL_PATH=".length());
        String expectedPrefix = pythonPath + File.pathSeparator;
        assertTrue(declPathValue.startsWith(expectedPrefix), "Expected PATH to start with " + expectedPrefix + ", got: " + declPathValue);
        assertTrue(declPathValue.length() > expectedPrefix.length(), "Expected preserved agent PATH entries after Python prefix, got: " + declPathValue);
    }

    @Test
    void testDeclarativeToolsWithNestedWithPython(JenkinsRule jenkins) throws Exception {
        File outerHome = jenkins.createTmpDir();
        new File(outerHome, "bin").mkdirs();
        File innerHome = jenkins.createTmpDir();
        new File(innerHome, "bin").mkdirs();

        PythonInstallation outerTool = new PythonInstallation("OuterPython", outerHome.getAbsolutePath(), Collections.emptyList());
        PythonInstallation innerTool = new PythonInstallation("InnerPython", innerHome.getAbsolutePath(), Collections.emptyList());
        jenkins.jenkins.getDescriptorByType(PythonInstallation.DescriptorImpl.class).setInstallations(outerTool, innerTool);

        WorkflowJob job = jenkins.createProject(WorkflowJob.class, "test-declarative-nested-with-python");
        job.setDefinition(new CpsFlowDefinition(
                "pipeline {\n" +
                "    agent any\n" +
                "    stages {\n" +
                "        stage('Nested Tools') {\n" +
                "            tools {\n" +
                "                python 'OuterPython'\n" +
                "            }\n" +
                "            steps {\n" +
                "                withPython(tool: 'InnerPython') {\n" +
                "                    script {\n" +
                "                        echo 'NESTED_PATH=' + env.PATH\n" +
                "                    }\n" +
                "                }\n" +
                "            }\n" +
                "        }\n" +
                "    }\n" +
                "}", true));

        WorkflowRun build = jenkins.buildAndAssertStatus(Result.SUCCESS, job);
        assertNotNull(build);

        String outerPath = File.separatorChar == '\\'
                ? outerHome.getAbsolutePath() + ";" + outerHome.getAbsolutePath() + "\\Scripts"
                : outerHome.getAbsolutePath() + "/bin";
        String innerPath = File.separatorChar == '\\'
                ? innerHome.getAbsolutePath() + ";" + innerHome.getAbsolutePath() + "\\Scripts"
                : innerHome.getAbsolutePath() + "/bin";
        String expectedPrefix = innerPath + File.pathSeparator + outerPath + File.pathSeparator;
        jenkins.assertLogContains("NESTED_PATH=" + expectedPrefix, build);
    }

    @Test
    void testProvisionVirtualenvCreatesUninitializedWorkspaceAndPreservesEnv(JenkinsRule jenkins) throws Exception {
        Assumptions.assumeFalse(Functions.isWindows(), "Uses a POSIX shell stub for python3");

        File dummyHome = jenkins.createTmpDir();
        File binDir = new File(dummyHome, "bin");
        assertTrue(binDir.mkdirs());

        File stubPython = new File(binDir, "python3");
        String script = "#!/bin/sh\n" +
                "echo \"STUB_PWD=$(pwd)\"\n" +
                "echo \"STUB_PATH=$PATH\"\n" +
                "echo \"STUB_PROXY=$HTTPS_PROXY\"\n" +
                "for arg in \"$@\"; do target=\"$arg\"; done\n" +
                "mkdir -p \"$target/bin\"\n" +
                "printf 'home = %s\\n' \"" + dummyHome.getAbsolutePath() + "\" > \"$target/pyvenv.cfg\"\n";
        Files.write(stubPython.toPath(), script.getBytes(StandardCharsets.UTF_8));
        assertTrue(stubPython.setExecutable(true));

        PythonInstallation tool = new PythonInstallation("StubVenvPython", dummyHome.getAbsolutePath(), Collections.emptyList());
        jenkins.jenkins.getDescriptorByType(PythonInstallation.DescriptorImpl.class).setInstallations(tool);

        // Intentionally run withPython(venv: ...) as the first step in a fresh workspace (no prior writeFile/sh)
        WorkflowJob job = jenkins.createProject(WorkflowJob.class, "test-venv-lazy-workspace");
        job.setDefinition(new CpsFlowDefinition(
                "node {\n" +
                "    withEnv(['HTTPS_PROXY=http://proxy.internal:8080']) {\n" +
                "        withPython(tool: 'StubVenvPython', venv: '.fresh-venv') {\n" +
                "            echo 'FRESH_VENV=' + env.VIRTUAL_ENV\n" +
                "            echo 'FRESH_PYTHONHOME=' + (env.PYTHONHOME ?: 'UNSET')\n" +
                "        }\n" +
                "    }\n" +
                "}", true));

        WorkflowRun build = jenkins.buildAndAssertStatus(Result.SUCCESS, job);
        assertNotNull(build);
        jenkins.assertLogContains("STUB_PROXY=http://proxy.internal:8080", build);
        jenkins.assertLogContains("STUB_PATH=" + dummyHome.getAbsolutePath() + "/bin:", build);
        jenkins.assertLogContains("FRESH_PYTHONHOME=UNSET", build);
        jenkins.assertLogContains("[withPython] Virtual environment created successfully.", build);
    }

    @Test
    void testBuildVenvExecutionEnvPreservesCurrentEnvAndPrependsPathUnix() {
        EnvVars currentEnv = new EnvVars();
        currentEnv.put("PATH", "/usr/local/bin:/usr/bin:/bin");
        currentEnv.put("HTTPS_PROXY", "http://proxy.internal:8080");

        Map<String, String> additions = new HashMap<>();
        additions.put("PATH", "/opt/python/bin");
        additions.put("UV_PYTHON", "/opt/python/bin/python3");

        EnvVars execEnv = WithPythonStepExecution.buildVenvExecutionEnv(currentEnv, additions);

        assertEquals("/opt/python/bin:/usr/local/bin:/usr/bin:/bin", execEnv.get("PATH"));
        assertNull(execEnv.get("PATH+PYTHON"));
        assertEquals("http://proxy.internal:8080", execEnv.get("HTTPS_PROXY"));
        assertEquals("/opt/python/bin/python3", execEnv.get("UV_PYTHON"));
    }

    @Test
    void testBuildVenvExecutionEnvPreservesWindowsMixedCasePath() {
        EnvVars currentEnv = new EnvVars();
        currentEnv.put("Path", "C:\\Windows\\System32;C:\\Windows");

        Map<String, String> additions = new HashMap<>();
        additions.put("PATH", "C:\\tools\\python;C:\\tools\\python\\Scripts");

        EnvVars execEnv = WithPythonStepExecution.buildVenvExecutionEnv(currentEnv, additions);

        assertEquals("C:\\tools\\python;C:\\tools\\python\\Scripts;C:\\Windows\\System32;C:\\Windows", execEnv.get("PATH"));
        assertNull(execEnv.get("PATH+PYTHON"));
    }

    @Test
    void testBuildVenvExecutionEnvUsesPathPlusConventionWhenCurrentEnvLacksPath() {
        Map<String, String> additions = new HashMap<>();
        additions.put("PATH", "/opt/python/bin");
        additions.put("LD_LIBRARY_PATH", "/usr/local/cuda/lib64");
        additions.put("PYTHONUNBUFFERED", "1");

        EnvVars execEnv = WithPythonStepExecution.buildVenvExecutionEnv(new EnvVars(), additions);

        assertNull(execEnv.get("PATH"));
        assertEquals("/opt/python/bin", execEnv.get("PATH+PYTHON"));
        assertNull(execEnv.get("LD_LIBRARY_PATH"));
        assertEquals("/usr/local/cuda/lib64", execEnv.get("LD_LIBRARY_PATH+PYTHON"));
        assertEquals("1", execEnv.get("PYTHONUNBUFFERED"));
    }
}
