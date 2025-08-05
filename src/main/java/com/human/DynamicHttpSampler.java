package com.human;

import org.apache.http.conn.ssl.TrustAllStrategy;
import org.apache.http.ssl.SSLContextBuilder;
import org.apache.http.ssl.SSLContexts;
import org.apache.http.conn.ssl.NoopHostnameVerifier;
import org.apache.http.impl.client.HttpClientBuilder;

import java.security.KeyStore;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.apache.jmeter.samplers.SampleResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A dynamic HTTP sampler for JMeter that enables execution of multiple HTTP requests
 * with individual sample creation and JMeter listener notification.
 *
 * <p>This class provides both synchronous and asynchronous HTTP request execution modes,
 * with proper JMeter integration including View Results Tree and Backend Listeners support.</p>
 *
 * <p>Features:</p>
 * <ul>
 *   <li>Support for all standard HTTP methods (GET, POST, PUT, DELETE, PATCH, HEAD, OPTIONS)</li>
 *   <li>Synchronous and asynchronous execution modes</li>
 *   <li>SSL certificate validation bypass for testing environments</li>
 *   <li>Thread-safe request collection</li>
 *   <li>Automatic resource management with AutoCloseable</li>
 *   <li>JMeter thread group specific listener notification</li>
 * </ul>
 *
 * @author JMeter Dynamic HTTP Library
 * @version 1.0
 * @since 1.0
 */
public class DynamicHttpSampler implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(DynamicHttpSampler.class);
    private final List<HttpRequestConfig> requests;
    private org.apache.http.impl.client.CloseableHttpClient httpClient;
    private final boolean ignoreSsl;
    private final boolean useAsync;
    private final int responseTimeout;
    private int maxResponseTimeout;
    private final int connectTimeout;
    private int maxConnectTimeout;
    private final JMeterListenerManager listenerManager;
    private KeyStore trustStore = null;
    private KeyStore keyStore = null;
    private char[] keyStorePassword = null;
    private volatile boolean closed = false;

    /**
     * Creates a new DynamicHttpSampler with default settings.
     * Default configuration: SSL ignore enabled, separate samples creation enabled, synchronous mode.
     */
    public DynamicHttpSampler() {
        this(true, true, true, 3, 30);
    }

    public DynamicHttpSampler(int responseTimeout) {
        this(true, true, true, 3, responseTimeout);
    }

    public DynamicHttpSampler(int connectTimeout, int responseTimeout) {
        this(true, true, true, connectTimeout, responseTimeout);
    }

    /**
     * Creates a new DynamicHttpSampler with SSL configuration.
     * Default configuration: separate samples creation enabled, synchronous mode.
     *
     * @param ignoreSsl whether to ignore SSL certificate validation
     */
    public DynamicHttpSampler(boolean ignoreSsl) {
        this(ignoreSsl, true, true, 3, 30);
    }

    /**
     * Creates a new DynamicHttpSampler with SSL and sample creation configuration.
     * Default configuration: synchronous mode.
     *
     * @param ignoreSsl             whether to ignore SSL certificate validation
     * @param createSeparateSamples whether to create separate samples in JMeter's View Results Tree
     */
    public DynamicHttpSampler(boolean ignoreSsl, boolean createSeparateSamples) {
        this(ignoreSsl, createSeparateSamples, true, 3, 30);
    }

    public DynamicHttpSampler(boolean ignoreSsl, boolean createSeparateSamples, boolean useAsync) {
        this(ignoreSsl, createSeparateSamples, useAsync, 3, 30);
    }

    public DynamicHttpSampler(boolean ignoreSsl, boolean createSeparateSamples, boolean useAsync, int responseTimeout) {
        this(ignoreSsl, createSeparateSamples, useAsync, 3, responseTimeout);
    }

    /**
     * Creates a new DynamicHttpSampler with full configuration control.
     *
     * @param ignoreSsl             whether to ignore SSL certificate validation (useful for testing environments)
     * @param createSeparateSamples whether to create separate samples in JMeter's View Results Tree
     * @param useAsync              whether to use asynchronous HTTP client for parallel request execution
     */
    public DynamicHttpSampler(boolean ignoreSsl, boolean createSeparateSamples, boolean useAsync, int connectTimeout, int responseTimeout) {
        this.requests = new CopyOnWriteArrayList<>();
        this.useAsync = useAsync;
        this.connectTimeout = connectTimeout;
        this.responseTimeout = responseTimeout;
        this.listenerManager = new JMeterListenerManager(createSeparateSamples);
        this.ignoreSsl = ignoreSsl;

        maxResponseTimeout = responseTimeout;
        maxConnectTimeout = connectTimeout;
    }

    public void setTrustStore(KeyStore trustStore) {
        this.trustStore = trustStore;
    }

    public void setKeyStore(KeyStore keyStore, String keyStorePassword) {
        this.keyStore = keyStore;
        this.keyStorePassword = keyStorePassword.toCharArray();
    }

    /**
     * Adds an HTTP request to the execution queue.
     *
     * @param name        the name/label for this request (will appear in JMeter results)
     * @param baseUrl     the base URL
     * @param method      the HTTP method (GET, POST, PUT, DELETE, PATCH, HEAD, OPTIONS)
     * @param path        the URL path (e.g., "/api/v1/users")
     * @param body        the request body (can be null for GET requests)
     * @param queryParams query parameters to append to URL (can be null)
     * @param headers     HTTP headers to include in request (can be null)
     * @param charset     character encoding for request body (e.g., "UTF-8")
     * @return this sampler instance for method chaining
     * @throws IllegalArgumentException if the method is not supported or URL is invalid
     */
    public DynamicHttpSampler addRequest(String name,
                                         String baseUrl,
                                         String method,
                                         String path,
                                         String body,
                                         Map<String, String> queryParams,
                                         Map<String, String> headers,
                                         String charset) {
        this.requests.add(
                new HttpRequestConfig(
                        name,
                        baseUrl,
                        method,
                        path,
                        body,
                        queryParams,
                        headers,
                        charset,
                        connectTimeout,
                        responseTimeout
                )
        );

        return this;
    }

    public DynamicHttpSampler addRequest(String name,
                                         String baseUrl,
                                         String method,
                                         String path,
                                         Map<String, String> body,
                                         Map<String, String> queryParams,
                                         Map<String, String> headers,
                                         String charset) {
        this.requests.add(
                new HttpRequestConfig(
                        name,
                        baseUrl,
                        method,
                        path,
                        body,
                        queryParams,
                        headers,
                        charset,
                        connectTimeout,
                        responseTimeout
                )
        );

        return this;
    }

    public DynamicHttpSampler addRequest(String name,
                                         String baseUrl,
                                         String method,
                                         String path,
                                         String body,
                                         Map<String, String> queryParams,
                                         Map<String, String> headers,
                                         String charset,
                                         int responseTimeout) {
        this.requests.add(
                new HttpRequestConfig(
                        name,
                        baseUrl,
                        method,
                        path,
                        body,
                        queryParams,
                        headers,
                        charset,
                        connectTimeout,
                        responseTimeout
                )
        );

        if (responseTimeout > maxResponseTimeout) maxResponseTimeout = responseTimeout;

        return this;
    }

    public DynamicHttpSampler addRequest(String name,
                                         String baseUrl,
                                         String method,
                                         String path,
                                         Map<String, String> body,
                                         Map<String, String> queryParams,
                                         Map<String, String> headers,
                                         String charset,
                                         int responseTimeout) {
        this.requests.add(
                new HttpRequestConfig(
                        name,
                        baseUrl,
                        method,
                        path,
                        body,
                        queryParams,
                        headers,
                        charset,
                        connectTimeout,
                        responseTimeout
                )
        );

        if (responseTimeout > maxResponseTimeout) maxResponseTimeout = responseTimeout;

        return this;
    }

    public DynamicHttpSampler addRequest(String name,
                                         String baseUrl,
                                         String method,
                                         String path,
                                         String body,
                                         Map<String, String> queryParams,
                                         Map<String, String> headers,
                                         String charset,
                                         int connectTimeout,
                                         int responseTimeout) {
        this.requests.add(
                new HttpRequestConfig(
                        name,
                        baseUrl,
                        method,
                        path,
                        body,
                        queryParams,
                        headers,
                        charset,
                        connectTimeout,
                        responseTimeout
                )
        );

        if (connectTimeout > maxConnectTimeout) maxConnectTimeout = connectTimeout;
        if (responseTimeout > maxResponseTimeout) maxResponseTimeout = responseTimeout;

        return this;
    }

    public DynamicHttpSampler addRequest(String name,
                                         String baseUrl,
                                         String method,
                                         String path,
                                         Map<String, String> body,
                                         Map<String, String> queryParams,
                                         Map<String, String> headers,
                                         String charset,
                                         int connectTimeout,
                                         int responseTimeout) {
        this.requests.add(
                new HttpRequestConfig(
                        name,
                        baseUrl,
                        method,
                        path,
                        body,
                        queryParams,
                        headers,
                        charset,
                        connectTimeout,
                        responseTimeout
                )
        );

        if (connectTimeout > maxConnectTimeout) maxConnectTimeout = connectTimeout;
        if (responseTimeout > maxResponseTimeout) maxResponseTimeout = responseTimeout;

        return this;
    }


    private SampleResult sendRequestAndGetSampleResult(HttpRequestConfig config) {
        long startTime = System.currentTimeMillis();

        try {
            try (org.apache.http.client.methods.CloseableHttpResponse response = httpClient.execute(config.getHttpRequest())) {
                long endTime = System.currentTimeMillis();

                return SampleResultBuilder.createSuccessfulSampleResult(
                        config,
                        response,
                        startTime,
                        endTime,
                        listenerManager.getContext()
                );
            }
        } catch (Exception e) {
            long endTime = System.currentTimeMillis();

            return SampleResultBuilder.createErrorSampleResult(
                    config,
                    e,
                    startTime,
                    endTime,
                    listenerManager.getContext()
            );
        }
    }

    private org.apache.http.impl.client.CloseableHttpClient createHttpClient() {
        HttpClientBuilder clientBuilder = HttpClientBuilder.create();

        if (ignoreSsl) {
            if (keyStore != null || trustStore != null) {
                throw new IllegalArgumentException("Cannot configure SSL trust all for sync client with keystore or truststore");
            }

            try {
                SSLContextBuilder sslBuilder = SSLContexts.custom();
                sslBuilder.loadTrustMaterial(TrustAllStrategy.INSTANCE);
                clientBuilder.setSSLContext(sslBuilder.build());
                clientBuilder.setSSLHostnameVerifier(NoopHostnameVerifier.INSTANCE);
            } catch (Exception e) {
                log.warn("Failed to configure SSL trust all for sync client: {}", e.getMessage(), e);
            }
        } else {
            try {
                SSLContextBuilder sslBuilder = new SSLContextBuilder();
                if (this.trustStore != null) {
                    sslBuilder.loadTrustMaterial(this.trustStore, null);
                }
                if (this.keyStore != null) {
                    sslBuilder.loadKeyMaterial(this.keyStore, this.keyStorePassword);
                }

                if (this.keyStore != null || this.trustStore != null) {
                    clientBuilder.setSSLContext(sslBuilder.build());
                }
            } catch (Exception e) {
                log.warn("Failed to configure SSL with key store and trust store for sync client: {}", e.getMessage(), e);
            }
        }

        return clientBuilder.build();
    }

    /**
     * Executes all queued requests using the configured mode (synchronous or asynchronous).
     * JMeter listeners will be automatically notified of the results.
     *
     * @return list of SampleResult objects, one for each executed request
     */
    public List<SampleResult> executeRequests() {
        return executeRequests(true);
    }

    /**
     * Executes all queued requests using the configured mode (synchronous or asynchronous).
     *
     * @param notifyListeners whether to notify JMeter listeners (View Results Tree, Backend Listeners, etc.)
     * @return list of SampleResult objects, one for each executed request
     */
    public List<SampleResult> executeRequests(boolean notifyListeners) {
        if (httpClient == null) {
            httpClient = createHttpClient();
        }

        if (requests.isEmpty()) {
            return new ArrayList<>();
        }

        if (useAsync) {
            return executeRequestsAsyncInternal(notifyListeners);
        } else {
            return executeRequestsSyncInternal(notifyListeners);
        }
    }

    private List<SampleResult> executeRequestsSyncInternal(boolean notifyListeners) {
        List<SampleResult> results = new ArrayList<>();

        for (HttpRequestConfig config : requests) {
            SampleResult result = sendRequestAndGetSampleResult(config);
            results.add(result);

            if (notifyListeners) {
                listenerManager.notifyListeners(result);
            }
        }

        return results;
    }

    private List<SampleResult> executeRequestsAsyncInternal(boolean notifyListeners) {
        List<SampleResult> results = Collections.synchronizedList(new ArrayList<>());
        ExecutorService executorService = Executors.newFixedThreadPool(requests.size());

        for (HttpRequestConfig config : requests) {
            executorService.submit(() -> {
                        SampleResult result = sendRequestAndGetSampleResult(config);
                        results.add(result);

                        if (notifyListeners) {
                            listenerManager.notifyListeners(result);
                        }
                    }
            );
        }

        executorService.shutdown();
        try {
            if (!executorService.awaitTermination((long) (maxConnectTimeout * 1.1 + maxResponseTimeout * 1.1), TimeUnit.SECONDS)) {
                executorService.shutdownNow();
            }
        } catch (InterruptedException e) {
            executorService.shutdownNow();
        }

        return results;
    }

    /**
     * Clears all queued requests from the sampler.
     * This does not affect requests that are currently executing.
     */
    public void clear() {
        requests.clear();
    }

    /**
     * Returns the number of requests currently queued for execution.
     *
     * @return the number of queued requests
     */
    public int getRequestCount() {
        return requests.size();
    }

    /**
     * Closes the HTTP client and releases all associated resources.
     * This method is idempotent and can be safely called multiple times.
     *
     * <p>It's recommended to use this sampler in a try-with-resources block
     * to ensure proper resource cleanup.</p>
     */
    @Override
    public void close() {
        if (closed) {
            return;
        }

        closed = true;
        requests.clear();

        try {
            if (httpClient != null) {
                httpClient.close();
            }
        } catch (Exception e) {
            log.warn("Error closing sync HttpClient: {}", e.getMessage(), e);
        }
    }
}