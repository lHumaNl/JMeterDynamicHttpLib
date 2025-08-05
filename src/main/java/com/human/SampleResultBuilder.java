package com.human;

import org.apache.http.Header;
import org.apache.http.HttpResponse;
import org.apache.jmeter.samplers.SampleResult;
import org.apache.jmeter.threads.JMeterContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.UnsupportedEncodingException;

/**
 * Utility class for building JMeter SampleResult objects from HTTP responses.
 *
 * <p>This class provides static methods to create properly configured SampleResult objects
 * that integrate seamlessly with JMeter's reporting infrastructure. It handles both
 * successful responses and error conditions, ensuring that timing, thread information,
 * and response data are correctly populated.</p>
 *
 * <p>The created SampleResult objects include:</p>
 * <ul>
 *   <li>Accurate timing information (start/end times)</li>
 *   <li>HTTP response codes and messages</li>
 *   <li>Request and response headers</li>
 *   <li>Request and response body data</li>
 *   <li>Thread group and thread information</li>
 *   <li>Success/failure status based on HTTP status codes</li>
 * </ul>
 *
 * @author JMeter Dynamic HTTP Library
 * @version 1.0
 * @since 1.0
 */
public class SampleResultBuilder {
    private static final Logger log = LoggerFactory.getLogger(SampleResultBuilder.class);

    /**
     * Creates a SampleResult object for a successful HTTP response.
     *
     * <p>This method constructs a complete SampleResult with all necessary metadata
     * including timing, response data, headers, and thread information.</p>
     *
     * @param config    the HTTP request configuration
     * @param response  the HTTP response from the server
     * @param startTime the request start time in milliseconds
     * @param endTime   the request end time in milliseconds
     * @param context   the JMeter context for thread information
     * @return a configured SampleResult object
     */
    public static SampleResult createSuccessfulSampleResult(HttpRequestConfig config, HttpResponse response,
                                                            long startTime, long endTime, JMeterContext context) {
        try {
            int statusCode = response.getStatusLine().getStatusCode();
            String responseBody = "";
            if (response.getEntity() != null) {
                responseBody = org.apache.http.util.EntityUtils.toString(response.getEntity(), config.getCharset());
            }

            // Create SampleResult
            SampleResult sampleResult = new SampleResult();
            sampleResult.setSampleLabel(config.getName());
            sampleResult.setURL(config.getHttpRequest().getURI().toURL());

            // Set timing information - must be done in correct order
            sampleResult.setStampAndTime(startTime, endTime - startTime);

            // Set request headers
            StringBuilder requestHeaders = new StringBuilder();
            for (Header header : config.getHttpRequest().getAllHeaders()) {
                requestHeaders.append(header.getName()).append(": ").append(header.getValue()).append("\n");
            }
            sampleResult.setRequestHeaders(requestHeaders.toString());

            // Set request data
            String requestData = config.getHttpRequest().getMethod() + " " + config.getHttpRequest().getURI().toString();
            if (config.getBody() != null) {
                requestData += "\n\n" + config.getBody();
            }
            sampleResult.setSamplerData(requestData);

            // Set response data
            sampleResult.setResponseCode(String.valueOf(statusCode));
            sampleResult.setResponseMessage(response.getStatusLine().getReasonPhrase());
            sampleResult.setResponseData(responseBody, config.getCharset());
            sampleResult.setSuccessful(statusCode >= 200 && statusCode < 300);
            sampleResult.setDataType(SampleResult.TEXT);
            sampleResult.setThreadName(getThreadInfo(context));

            // Set additional response metadata
            sampleResult.setBytes((long) responseBody.getBytes(config.getCharset()).length);
            sampleResult.setSentBytes(config.getBody() != null ? config.getBody().getBytes(config.getCharset()).length : 0);

            // Set content type if available
            if (response.getFirstHeader("Content-Type") != null) {
                sampleResult.setContentType(response.getFirstHeader("Content-Type").getValue());
            }

            // Set response headers
            StringBuilder responseHeaders = new StringBuilder();
            for (org.apache.http.Header header : response.getAllHeaders()) {
                responseHeaders.append(header.getName()).append(": ").append(header.getValue()).append("\n");
            }
            sampleResult.setResponseHeaders(responseHeaders.toString());

            return sampleResult;
        } catch (Exception e) {
            return createErrorSampleResult(config, e, startTime, endTime, context);
        }
    }

    /**
     * Creates a SampleResult object for a failed HTTP request.
     *
     * <p>This method constructs a SampleResult that indicates failure,
     * including the exception message and proper timing information.</p>
     *
     * @param config    the HTTP request configuration
     * @param e         the exception that caused the failure
     * @param startTime the request start time in milliseconds
     * @param endTime   the request end time in milliseconds
     * @param context   the JMeter context for thread information
     * @return a configured SampleResult object indicating failure
     */
    public static SampleResult createErrorSampleResult(HttpRequestConfig config, Exception e,
                                                       long startTime, long endTime, JMeterContext context) {
        log.error("{} - Error: {}", config.getName(), e.getMessage(), e);

        // Create error SampleResult
        SampleResult sampleResult = new SampleResult();
        sampleResult.setSampleLabel(config.getName() + " (ERROR)");

        // Set timing information - must be done in correct order
        sampleResult.setStampAndTime(startTime, endTime - startTime);

        sampleResult.setResponseCode("500");
        sampleResult.setResponseMessage("Error");
        String errorMessage = "Error: " + e.getMessage();
        sampleResult.setResponseData(errorMessage, config.getCharset());
        sampleResult.setSuccessful(false);
        sampleResult.setThreadName(getThreadInfo(context));
        sampleResult.setDataType(SampleResult.TEXT);

        // Set error response metadata
        try {
            sampleResult.setBytes((long) errorMessage.getBytes(config.getCharset()).length);
        } catch (UnsupportedEncodingException ex) {
            sampleResult.setBytes(0L);
        }
        try {
            sampleResult.setSentBytes(config.getBody() != null ? config.getBody().getBytes(config.getCharset()).length : 0);
        } catch (UnsupportedEncodingException ex) {
            sampleResult.setSentBytes(0);
        }

        return sampleResult;
    }

    /**
     * Extracts thread name information from the JMeter context.
     *
     * @param context the JMeter context
     * @return the thread name, or current thread name if context is unavailable
     */
    private static String getThreadInfo(JMeterContext context) {
        try {
            // First try to get from JMeter context
            if (context != null && context.getThread() != null) {
                String threadName = context.getThread().getThreadName();
                if (threadName != null && !threadName.isEmpty()) {
                    return threadName;
                }
            }

            // Fallback to current thread name
            String currentThreadName = Thread.currentThread().getName();
            if (currentThreadName != null && !currentThreadName.isEmpty()) {
                return currentThreadName;
            }

            return "JMeter Thread";
        } catch (Exception e) {
            return Thread.currentThread().getName();
        }
    }
}