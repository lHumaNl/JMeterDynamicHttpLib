package com.human;

import org.apache.http.client.config.CookieSpecs;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.*;
import org.apache.http.client.utils.URIBuilder;
import org.apache.http.entity.ContentType;
import org.apache.http.entity.StringEntity;
import org.apache.http.entity.mime.MultipartEntityBuilder;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Map;

/**
 * Configuration class that encapsulates all parameters needed for an HTTP request.
 *
 * <p>This class handles the construction of Apache HttpClient request objects
 * with proper URL building, query parameters, headers, and request body handling.</p>
 *
 * <p>Supported HTTP methods:</p>
 * <ul>
 *   <li>GET - Retrieve data from server</li>
 *   <li>POST - Submit data to server</li>
 *   <li>PUT - Update/replace resource on server</li>
 *   <li>DELETE - Remove resource from server</li>
 *   <li>PATCH - Partially update resource on server</li>
 *   <li>HEAD - Retrieve headers only</li>
 *   <li>OPTIONS - Get allowed methods for resource</li>
 * </ul>
 *
 * @author JMeter Dynamic HTTP Library
 * @version 1.0
 * @since 1.0
 */
public class HttpRequestConfig {

    /**
     * Enumeration of supported HTTP methods.
     */
    public enum HttpMethod {
        /**
         * HTTP GET method for retrieving data
         */
        GET,
        /**
         * HTTP POST method for submitting data
         */
        POST,
        /**
         * HTTP PUT method for updating/replacing resources
         */
        PUT,
        /**
         * HTTP DELETE method for removing resources
         */
        DELETE,
        /**
         * HTTP PATCH method for partial updates
         */
        PATCH,
        /**
         * HTTP HEAD method for retrieving headers only
         */
        HEAD,
        /**
         * HTTP OPTIONS method for getting allowed methods
         */
        OPTIONS
    }

    private final String name;
    private final HttpRequestBase httpRequest;
    private final String charset;
    private final String body;

    /**
     * Creates a new HTTP request configuration.
     *
     * @param name        the name/label for this request
     * @param baseUrl     the base URL
     * @param method      the HTTP method as string (case-insensitive)
     * @param path        the URL path (e.g., "/api/v1/users")
     * @param body        the request body content (can be null)
     * @param queryParams map of query parameters to append to URL (can be null)
     * @param headers     map of HTTP headers to include (can be null)
     * @param charset     character encoding for the request body
     * @throws IllegalArgumentException if the HTTP method is not supported or URL is malformed
     */
    public HttpRequestConfig(String name,
                             String baseUrl,
                             String method,
                             String path,
                             String body,
                             Map<String, String> queryParams,
                             Map<String, String> headers,
                             String charset,
                             int connectTimeout,
                             int responseTimeout) {
        this.name = name;
        this.charset = charset;
        this.body = body;

        baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        path = !path.startsWith("/") ? "/" + path : path;

        this.httpRequest = getHttpRequestBase(
                HttpMethod.valueOf(method.toUpperCase().trim()),
                getUri(baseUrl, path, queryParams),
                this.body,
                this.charset);

        RequestConfig requestConfig = RequestConfig.custom()
                .setCookieSpec(CookieSpecs.STANDARD)
                .setConnectTimeout(connectTimeout * 1000)
                .setSocketTimeout(responseTimeout * 1000)
                .build();
        this.httpRequest.setConfig(requestConfig);

        if (headers != null) {
            for (Map.Entry<String, String> header : headers.entrySet()) {
                httpRequest.setHeader(header.getKey(), header.getValue());
            }
        }
    }

    public HttpRequestConfig(String name,
                             String baseUrl,
                             String method,
                             String path,
                             Map<String, String> paramBody,
                             Map<String, String> queryParams,
                             Map<String, String> headers,
                             String charset,
                             int connectTimeout,
                             int responseTimeout) {
        this.name = name;
        this.charset = charset;
        this.body = paramBody != null ? paramBody.toString() : null;

        baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        path = !path.startsWith("/") ? "/" + path : path;

        this.httpRequest = getHttpRequestBase(
                HttpMethod.valueOf(method.toUpperCase().trim()),
                getUri(baseUrl, path, queryParams),
                paramBody,
                this.charset);

        RequestConfig requestConfig = RequestConfig.custom()
                .setCookieSpec(CookieSpecs.STANDARD)
                .setConnectTimeout(connectTimeout * 1000)
                .setSocketTimeout(responseTimeout * 1000)
                .build();
        this.httpRequest.setConfig(requestConfig);

        if (headers != null) {
            for (Map.Entry<String, String> header : headers.entrySet()) {
                httpRequest.setHeader(header.getKey(), header.getValue());
            }
        }
    }

    /**
     * Returns the name/label of this request.
     *
     * @return the request name
     */
    public String getName() {
        return name;
    }

    /**
     * Returns the constructed Apache HttpClient request object.
     *
     * @return the HTTP request object ready for execution
     */
    public HttpRequestBase getHttpRequest() {
        return httpRequest;
    }

    /**
     * Returns the character encoding used for the request body.
     *
     * @return the charset (e.g., "UTF-8")
     */
    public String getCharset() {
        return charset;
    }

    /**
     * Returns the request body content.
     *
     * @return the request body as string, or null if no body
     */
    public String getBody() {
        return body;
    }

    /**
     * Returns the HTTP method for this request.
     *
     * @return the HTTP method enum
     */

    private URI getUri(String baseUrl, String path, Map<String, String> queryParams) {
        try {
            URIBuilder uriBuilder = new URIBuilder(baseUrl + path);
            if (queryParams != null) {
                for (Map.Entry<String, String> param : queryParams.entrySet()) {
                    uriBuilder.addParameter(param.getKey(), param.getValue());
                }
            }

            return uriBuilder.build();
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("Invalid URI: " + baseUrl + path, e);
        }
    }

    private static HttpRequestBase getHttpRequestBase(HttpMethod method, URI uri, Map<String, String> body, String charset) {
        switch (method) {
            case POST:
                HttpPost post = new HttpPost(uri);
                if (body != null) {
                    MultipartEntityBuilder builder = MultipartEntityBuilder.create();
                    ContentType contentType = ContentType.create("text/plain", charset);
                    for (Map.Entry<String, String> entry : body.entrySet()) {
                        builder.addTextBody(entry.getKey(), entry.getValue(), contentType);
                    }
                    post.setEntity(builder.build());
                }
                return post;
            case PUT:
                HttpPut put = new HttpPut(uri);
                if (body != null) {
                    MultipartEntityBuilder builder = MultipartEntityBuilder.create();
                    ContentType contentType = ContentType.create("text/plain", charset);
                    for (Map.Entry<String, String> entry : body.entrySet()) {
                        builder.addTextBody(entry.getKey(), entry.getValue(), contentType);
                    }
                    put.setEntity(builder.build());
                }
                return put;
            case PATCH:
                HttpPatch patch = new HttpPatch(uri);
                if (body != null) {
                    MultipartEntityBuilder builder = MultipartEntityBuilder.create();
                    ContentType contentType = ContentType.create("text/plain", charset);
                    for (Map.Entry<String, String> entry : body.entrySet()) {
                        builder.addTextBody(entry.getKey(), entry.getValue(), contentType);
                    }
                    patch.setEntity(builder.build());
                }
                return patch;
            default:
                throw new UnsupportedOperationException("Method not supported for multipart body: " + method);
        }
    }

    private static HttpRequestBase getHttpRequestBase(HttpMethod method, URI uri, String body, String charset) {
        switch (method) {
            case GET:
                return new HttpGet(uri);
            case POST:
                HttpPost post = new HttpPost(uri);
                if (body != null) {
                    StringEntity entity = new StringEntity(body, charset);
                    post.setEntity(entity);
                }
                return post;
            case PUT:
                HttpPut put = new HttpPut(uri);
                if (body != null) {
                    StringEntity entity = new StringEntity(body, charset);
                    put.setEntity(entity);
                }
                return put;
            case DELETE:
                return new HttpDelete(uri);
            case PATCH:
                HttpPatch patch = new HttpPatch(uri);
                if (body != null) {
                    StringEntity entity = new StringEntity(body, charset);
                    patch.setEntity(entity);
                }
                return patch;
            case HEAD:
                return new HttpHead(uri);
            case OPTIONS:
                return new HttpOptions(uri);
            default:
                throw new UnsupportedOperationException("Method not supported: " + method);
        }
    }
}