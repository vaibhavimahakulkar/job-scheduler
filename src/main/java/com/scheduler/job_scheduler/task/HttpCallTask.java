package com.scheduler.job_scheduler.task;
import org.springframework.stereotype.Component;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

@Component
public class HttpCallTask implements JobTask {

    private final HttpClient client = HttpClient.newHttpClient();

    @Override
    public void execute(JobContext context) throws Exception {
        String url = context.getJob().getPayload();
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).GET().build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        int code = response.statusCode();
        if (code < 200 || code >= 300) {
            throw new RuntimeException("HTTP call failed with status " + code);
        }
    }
}
