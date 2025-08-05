# JMeter Dynamic HTTP Library

A Java library for Apache JMeter that enables dynamic HTTP request execution with individual sample creation
and proper JMeter integration.

## Overview

This library allows JSR223 Samplers to execute multiple HTTP requests dynamically while creating individual samples in
JMeter's View Results Tree and properly notifying Backend Listeners (like InfluxDB, Graphite, etc.).

### Key Features

- **Dynamic Request Creation**: Build and execute multiple HTTP requests programmatically
- **Dual Execution Modes**: Support for both synchronous and asynchronous request execution
- **Full HTTP Method Support**: GET, POST, PUT, DELETE, PATCH, HEAD, OPTIONS
- **Multipart/form-data**: Support for multipart/form-data requests
- **JMeter Integration**: Seamless integration with View Results Tree, Backend Listeners, and reporting components
- **Thread Group Isolation**: Listeners are discovered and notified per thread group
- **SSL Configuration**: Optional SSL certificate validation bypass for testing environments
- **Resource Management**: Automatic cleanup with AutoCloseable implementation
- **Thread Safety**: Concurrent-safe request collection and execution

## Quick Start

### 1. Installation

1. Build the library:
   ```bash
   mvn clean package
   ```

2. Copy the generated JAR to JMeter's lib/ext directory:
   ```bash
   cp target/jmeter-dynamic-http-lib-*.*.jar $JMETER_HOME/lib/ext/
   ```

3. Restart JMeter

### 2. Basic Usage

Create a JSR223 Sampler in your JMeter test plan and use the following Groovy code:

```groovy
import com.human.DynamicHttpSampler

// Create sampler with default settings (SSL ignore enabled, sync mode)
def sampler = new DynamicHttpSampler()

// Add HTTP requests
sampler.addRequest("Get Users", "https://api.example.com", "GET", "/users",
        null, null, ["Authorization": "Bearer token"], "UTF-8")
```

# JMeter Dynamic HTTP Library

A powerful Java library for Apache JMeter that enables dynamic HTTP request execution with individual sample creation
and proper JMeter integration.

## Overview

This library allows JSR223 Samplers to execute multiple HTTP requests dynamically while creating individual samples in
JMeter's View Results Tree and properly notifying Backend Listeners (like InfluxDB, Graphite, etc.).

### Key Features

- **Dynamic Request Creation**: Build and execute multiple HTTP requests programmatically
- **Dual Execution Modes**: Support for both synchronous and asynchronous request execution
- **Full HTTP Method Support**: GET, POST, PUT, DELETE, PATCH, HEAD, OPTIONS
- **Multipart/form-data**: Support for multipart/form-data requests
- **JMeter Integration**: Seamless integration with View Results Tree, Backend Listeners, and reporting components
- **Thread Group Isolation**: Listeners are discovered and notified per thread group
- **Advanced SSL/TLS Control**: Full support for custom `KeyStore` (for client certificates/mTLS) and `TrustStore` (for
  custom server CAs).
- **Resource Management**: Automatic cleanup with AutoCloseable implementation
- **Thread Safety**: Concurrent-safe request collection and execution

## Quick Start

### 1. Installation

1. Build the library:
   ```bash
   mvn clean package
   ```

2. Copy the generated JAR to JMeter's lib/ext directory:
   ```bash
   cp target/jmeter-dynamic-http-lib-*.*.jar $JMETER_HOME/lib/ext/
   ```

3. Restart JMeter

### 2. Basic Usage

Create a JSR223 Sampler in your JMeter test plan and use the following Groovy code:

```groovy
import com.human.DynamicHttpSampler

// Create sampler with default settings (SSL ignore enabled, sync mode)
try (def sampler = new DynamicHttpSampler()) {

    // Add HTTP requests
    sampler.addRequest("Get Users", "https://api.example.com", "GET", "/users",
            null, null, ["Authorization": "Bearer token"], "UTF-8")

    sampler.addRequest("Create User", "https://api.example.com", "POST", "/users",
            '''{"name": "John", "email": "john@example.com"}''',
            null, ["Content-Type": "application/json"], "UTF-8")

    // Execute all requests and get results
    def results = sampler.executeRequests()

    // Process results
    results.eachWithIndex { result, index ->
        vars.put("request${index + 1}_code", result.getResponseCode())
        vars.put("request${index + 1}_success", result.isSuccessful().toString())
    }

    log.info("Executed ${results.size()} requests")
}
```

## API Reference

### DynamicHttpSampler

The main class for managing and executing HTTP requests.

#### Constructors

```java
// Default constructor (SSL ignore: true, sync mode)
DynamicHttpSampler();

// With response timeout
DynamicHttpSampler(int responseTimeout);

// With connect and response timeouts
DynamicHttpSampler(int connectTimeout, int responseTimeout);

// With SSL configuration
DynamicHttpSampler(boolean ignoreSsl);

// Full configuration control
DynamicHttpSampler(boolean ignoreSsl, boolean createSeparateSamples, boolean useAsync, int connectTimeout, int responseTimeout);
```

#### Key Methods

```java
// --- SSL/TLS Configuration ---

// Sets a custom TrustStore to verify server certificates against.
// Disables the default 'ignoreSsl' behavior if set.
void setTrustStore(KeyStore trustStore);

// Sets a custom KeyStore for client certificate authentication (mTLS).
void setKeyStore(KeyStore keyStore, char[] keyStorePassword);


// --- Request Building ---

// Add an HTTP request to the execution queue
DynamicHttpSampler addRequest(String name, String baseUrl, String method,
                              String path, String body, Map<String, String> queryParams,
                              Map<String, String> headers, String charset);

// Overloaded methods for multipart bodies, custom timeouts, etc. are available...


// --- Execution and Control ---

// Execute all queued requests
List<SampleResult> executeRequests();

// Execute with optional listener notification
List<SampleResult> executeRequests(boolean notifyListeners);

// Get number of queued requests
int getRequestCount();

// Clear all queued requests
void clear();

// Close and release resources
void close();
```

## Advanced SSL/TLS Configuration

The library provides fine-grained control over SSL/TLS connections, including support for mutual TLS (mTLS).

### Ignoring SSL Validation (For Testing)

For simple test environments, you can disable SSL certificate validation.

```groovy
// The 'true' flag ignores all SSL certificate errors.
def sampler = new DynamicHttpSampler(true)
```

### Using a Custom TrustStore

To trust a specific self-signed server certificate or a private Certificate Authority (CA), you can provide a custom
`TrustStore`.

```groovy
// sampler is an instance of com.human.DynamicHttpSampler
// trustStore is an instance of java.security.KeyStore
sampler.setTrustStore(trustStore)
```

### Using a KeyStore for Client Authentication (mTLS)

For scenarios requiring client certificate authentication (mTLS), you can provide a `KeyStore` containing your private
key and certificate.

```groovy
// sampler is an instance of com.human.DynamicHttpSampler
// keyStore is an instance of java.security.KeyStore
// password is a String
sampler.setKeyStore(keyStore, password)
```

## Advanced Usage

### Custom SSL/TLS with setUp Thread Group

For better performance and separation of concerns, it's recommended to load your KeyStore/TrustStore files once in a
`setUp Thread Group` and share the objects via JMeter properties.

#### 1. `setUp Thread Group` - Load Keystores

Add a JSR223 Sampler to your `setUp Thread Group` with the following Groovy code:

```groovy
import java.security.KeyStore
import java.io.FileInputStream

// --- Load TrustStore (for server verification) ---
def trustStoreFile = "C:/path/to/your_truststore.jks"
def trustStorePassword = "truststore_password"
def trustStore = KeyStore.getInstance("JKS")

new FileInputStream(trustStoreFile).withStream { stream ->
    trustStore.load(stream, trustStorePassword.toCharArray())
}
props.put("mySharedTrustStore", trustStore)


// --- Load KeyStore (for client authentication) ---
def keyStoreFile = "C:/path/to/your_client_keystore.p12"
def keyStorePassword = "keystore_password"
def keyStore = KeyStore.getInstance("PKCS12") // Use "JKS" or "PKCS12" as needed

new FileInputStream(keyStoreFile).withStream { stream ->
    keyStore.load(stream, keyStorePassword.toCharArray())
}
props.put("mySharedKeyStore", keyStore)
// Store the password securely as a char array
props.put("mySharedKeyStorePassword", keyStorePassword.toCharArray())

log.info("Custom KeyStores have been loaded and shared.")
```

#### 2. `Thread Group` - Use Keystores in Sampler

Add a JSR223 Sampler to your main `Thread Group` to execute the requests.

```groovy
import com.human.DynamicHttpSampler
import java.security.KeyStore

// Retrieve the shared objects from JMeter properties
def trustStore = props.get("mySharedTrustStore")
def keyStore = props.get("mySharedKeyStore")
def keyStorePass = props.get("mySharedKeyStorePassword")

// Use try-with-resources for automatic cleanup
try (def sampler = new DynamicHttpSampler(false)) { // 'false' to enable SSL validation

    // Configure the sampler with the custom stores
    sampler.setTrustStore(trustStore)
    sampler.setKeyStore(keyStore, keyStorePass)

    // Add requests that require mTLS
    sampler.addRequest("Secure API Call", "https://secure.api.example.com", "GET", "/data",
            null, null, ["X-API-Key": "my-key"], "UTF-8")

    def results = sampler.executeRequests()

    // Process results...
    log.info("Executed ${results.size()} secure requests.")

} catch (Exception e) {
    log.error("An error occurred", e)
}
```

### Method Chaining

```groovy
def results = new DynamicHttpSampler()
        .addRequest("Login", "https://api.example.com", "POST", "/auth/login", loginBody, null, headers, "UTF-8")
        .addRequest("Get Profile", "https://api.example.com", "GET", "/profile", null, null, headers, "UTF-8")
        .addRequest("Update Profile", "https://api.example.com", "PUT", "/profile", updateBody, null, headers, "UTF-8")
        .executeRequests()
```

### Multipart/form-data requests

```groovy
def sampler = new DynamicHttpSampler()

def body = ["param1": "value1", "param2": "value2"]

sampler.addRequest("Multipart Request", "https://api.example.com", "POST", "/upload",
        body, null, headers, "UTF-8")

sampler.executeRequests()
```

## Architecture

### Core Components

1. **DynamicHttpSampler**: Main orchestrator class
2. **HttpRequestConfig**: Request configuration container
3. **JMeterListenerManager**: Handles JMeter listener discovery and notification
4. **SampleResultBuilder**: Creates properly formatted SampleResult objects

## Technical Requirements

- **Java**: 8 or higher
- **JMeter**: 5.4.2 or higher
- **Dependencies**: All dependencies are provided by JMeter (no additional JARs needed)

## License

This library is provided as-is for use with Apache JMeter testing frameworks.

// Execute all requests and get results
def results = sampler.executeRequests()

// Process results
results.eachWithIndex { result, index ->
vars.put("request${index + 1}_code", result.getResponseCode())
vars.put("request${index + 1}_success", result.isSuccessful().toString())
}

log.info("Executed ${results.size()} requests")

```

## API Reference

### DynamicHttpSampler

The main class for managing and executing HTTP requests.

#### Constructors

```java
// Default constructor (SSL ignore: true, separate samples: true, sync mode, connectTimeout: 3s, responseTimeout: 30s)
DynamicHttpSampler();

// With response timeout
DynamicHttpSampler(int responseTimeout);

// With connect and response timeouts
DynamicHttpSampler(int connectTimeout, int responseTimeout);

// With SSL configuration
DynamicHttpSampler(boolean ignoreSsl);

// With SSL and sample creation configuration
DynamicHttpSampler(boolean ignoreSsl, boolean createSeparateSamples);

// With SSL, sample creation and async mode configuration
DynamicHttpSampler(boolean ignoreSsl, boolean createSeparateSamples, boolean useAsync);

// With SSL, sample creation, async mode and response timeout configuration
DynamicHttpSampler(boolean ignoreSsl, boolean createSeparateSamples, boolean useAsync, int responseTimeout);

// Full configuration control
DynamicHttpSampler(boolean ignoreSsl, boolean createSeparateSamples, boolean useAsync, int connectTimeout, int responseTimeout);
```

#### Key Methods

```java
// Add HTTP request with String body
DynamicHttpSampler addRequest(String name, String baseUrl, String method,
                              String path, String body, Map<String, String> queryParams,
                              Map<String, String> headers, String charset);

// Add HTTP request with Map body (for multipart/form-data)
DynamicHttpSampler addRequest(String name, String baseUrl, String method,
                              String path, Map<String, String> body, Map<String, String> queryParams,
                              Map<String, String> headers, String charset);

// Add HTTP request with String body and response timeout
DynamicHttpSampler addRequest(String name, String baseUrl, String method,
                              String path, String body, Map<String, String> queryParams,
                              Map<String, String> headers, String charset, int responseTimeout);

// Add HTTP request with Map body and response timeout
DynamicHttpSampler addRequest(String name, String baseUrl, String method,
                              String path, Map<String, String> body, Map<String, String> queryParams,
                              Map<String, String> headers, String charset, int responseTimeout);

// Add HTTP request with String body and connect/response timeouts
DynamicHttpSampler addRequest(String name, String baseUrl, String method,
                              String path, String body, Map<String, String> queryParams,
                              Map<String, String> headers, String charset, int connectTimeout, int responseTimeout);

// Add HTTP request with Map body and connect/response timeouts
DynamicHttpSampler addRequest(String name, String baseUrl, String method,
                              String path, Map<String, String> body, Map<String, String> queryParams,
                              Map<String, String> headers, String charset, int connectTimeout, int responseTimeout);

// Execute all requests with JMeter listener notification
List<SampleResult> executeRequests();

// Execute with optional listener notification
List<SampleResult> executeRequests(boolean notifyListeners);

// Get number of queued requests
int getRequestCount();

// Clear all queued requests
void clear();

// Close and release resources
void close();
```

## Configuration Options

### SSL Configuration

```groovy
// Ignore SSL certificates (useful for testing)
def sampler = new DynamicHttpSampler(true)
```

```groovy
// Validate SSL certificates (production)
def sampler = new DynamicHttpSampler(false)
```

### Sample Creation Modes

```groovy
// Create separate samples in View Results Tree (default)
def sampler = new DynamicHttpSampler(true, true)
```

```groovy
// Create sub-samples only
def sampler = new DynamicHttpSampler(true, false)
```

### Execution Modes

```groovy
// Synchronous execution (sequential, default)
def sampler = new DynamicHttpSampler(true, true, false)
```

```groovy
// Asynchronous execution (parallel)
def sampler = new DynamicHttpSampler(true, true, true)
```

## Advanced Usage

### Method Chaining

```groovy
def results = new DynamicHttpSampler()
        .addRequest("Login", "https://api.example.com", "POST", "/auth/login", loginBody, null, headers, "UTF-8")
        .addRequest("Get Profile", "https://api.example.com", "GET", "/profile", null, null, headers, "UTF-8")
        .addRequest("Update Profile", "https://api.example.com", "PUT", "/profile", updateBody, null, headers, "UTF-8")
        .executeRequests()
```

### Multipart/form-data requests

```groovy
def sampler = new DynamicHttpSampler()

def body = ["param1": "value1", "param2": "value2"]

sampler.addRequest("Multipart Request", "https://api.example.com", "POST", "/upload",
        body, null, headers, "UTF-8")

sampler.executeRequests()
```

### Resource Management

```groovy
// Recommended: use try-with-resources for automatic cleanup
try (def sampler = new DynamicHttpSampler()) {
    sampler.addRequest("Test Request", "https://httpbin.org", "GET", "/get", null, null, null, "UTF-8")
    def results = sampler.executeRequests()
    // Process results
} // Automatically closed
```

### Error Handling

```groovy
def sampler = new DynamicHttpSampler()
sampler.addRequest("Test", "https://invalid-url", "GET", "/", null, null, null, "UTF-8")

def results = sampler.executeRequests()
results.each { result ->
    if (result.isSuccessful()) {
        log.info("Success: ${result.getSampleLabel()}")
    } else {
        log.error("Failed: ${result.getSampleLabel()} - ${result.getResponseMessage()}")
    }
}
```

## Architecture

### Core Components

1. **DynamicHttpSampler**: Main orchestrator class
2. **HttpRequestConfig**: Request configuration container
3. **JMeterListenerManager**: Handles JMeter listener discovery and notification
4. **SampleResultBuilder**: Creates properly formatted SampleResult objects

## Technical Requirements

- **Java**: 8 or higher
- **JMeter**: 5.4.2 or higher
- **Dependencies**: All dependencies are provided by JMeter (no additional JARs needed)

## Performance Considerations

### Synchronous Mode

- Requests execute sequentially
- Lower memory usage
- Predictable execution order
- Suitable for dependent requests

### Asynchronous Mode

- Requests execute in parallel
- Higher throughput
- Uses CountDownLatch for synchronization
- Suitable for independent requests

## Contributing

This library is designed to be extensible. Key extension points:

1. **Custom SampleResult builders** for specialized response handling
2. **Custom listener managers** for different JMeter integrations
3. **Custom request configurations** for specialized protocols

## License

This library is provided as-is for use with Apache JMeter testing frameworks.

## Version History

### 1.0.0

- Initial release
- Support for all standard HTTP methods
- Synchronous and asynchronous execution modes
- JMeter listener integration
- Thread group isolation
- SSL configuration options
- Comprehensive Javadoc documentation