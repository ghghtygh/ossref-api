package com.ossref.batch.runner;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.launch.JobLauncher;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("GithubSyncJobRunner 단위 테스트")
class GithubSyncJobRunnerTest {

    @Mock
    private JobLauncher jobLauncher;

    @Mock
    private Job githubSyncJob;

    @InjectMocks
    private GithubSyncJobRunner runner;

    @Test
    @DisplayName("run 호출 시 runAt 파라미터로 jobLauncher가 실행된다")
    void run_launches_job_with_runAt_parameter() throws Exception {
        ArgumentCaptor<JobParameters> captor = ArgumentCaptor.forClass(JobParameters.class);

        runner.run(null);

        verify(jobLauncher).run(eq(githubSyncJob), captor.capture());
        JobParameters params = captor.getValue();
        assertThat(params.getLong("runAt"))
                .as("runAt 파라미터가 long으로 주입되어야 한다")
                .isNotNull()
                .isPositive();
    }

    @Test
    @DisplayName("두 번 연속 호출하면 매번 다른 runAt 값으로 launch되어 새 JobInstance가 생성된다 (회귀: '[{}]' 빈 파라미터로 인한 'Step already complete' 방지)")
    void run_uses_unique_parameter_each_call() throws Exception {
        ArgumentCaptor<JobParameters> captor = ArgumentCaptor.forClass(JobParameters.class);

        runner.run(null);
        Thread.sleep(2);
        runner.run(null);

        verify(jobLauncher, times(2)).run(eq(githubSyncJob), captor.capture());
        List<JobParameters> all = captor.getAllValues();
        Long first = all.get(0).getLong("runAt");
        Long second = all.get(1).getLong("runAt");

        assertThat(first).isNotNull();
        assertThat(second).isNotNull();
        assertThat(second).isGreaterThan(first);
    }
}
