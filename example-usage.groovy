import com.human.DynamicHttpSampler
import groovy.json.JsonOutput

// --- Configuration ---
// These variables can be defined in a JMeter User Defined Variables element
// or passed as properties.
def trustStore = props.get("mySharedTrustStore")
def keyStore = props.get("mySharedKeyStore")
def keyStorePass = props.get("mySharedKeyStorePassword")
def protocol = vars.get("protocol", "https")
def host = vars.get("host", "httpbin.org")
def port = vars.get("port", "443")
def connectTimeout = 5 // in seconds
def responseTimeout = 30 // in seconds
def useAsync = vars.get("useAsync", "true").toBoolean()
def ignoreSsl = vars.get("ignoreSsl", "true").toBoolean()

def baseUrl = "${protocol}://${host}"
if (port != "80" && port != "443") {
    baseUrl += ":${port}"
}

// --- Headers and Body ---
def commonHeaders = [
        "Accept-Encoding": "gzip, deflate, br",
        "Accept-Language": "en-US,en;q=0.9"
]

def jsonHeaders = commonHeaders + ["Content-Type": "application/json"]

def userPayload = [
        name  : "user",
        job   : "Performance Engineer",
        skills: ["Java", "Groovy", "JMeter"]
]
def jsonBody = JsonOutput.toJson(userPayload)

def multipartBody = [
        "field1": "value1",
        "field2": "This is a text field"
]

// --- Sampler Execution ---
// Using try-with-resources to ensure the client is closed automatically
try (def sampler = new DynamicHttpSampler(ignoreSsl, true, useAsync, connectTimeout, responseTimeout)) {
    sampler.setTrustStore(trustStore) // Optional
    sampler.setKeyStore(keyStore, keyStorePass) // Optional
    log.info("Starting dynamic requests to ${baseUrl}")

    // Chain multiple requests using the fluent API
    sampler
            .addRequest("GET Request",
                    baseUrl,
                    "GET",
                    "/get",
                    null, // No body for GET
                    ["param1": "value1", "param2": "value2"], // Query params
                    commonHeaders,
                    "UTF-8")
            .addRequest("POST JSON Request",
                    baseUrl,
                    "POST",
                    "/post",
                    jsonBody,
                    null, // No query params
                    jsonHeaders,
                    "UTF-8")
            .addRequest("PUT Request",
                    baseUrl,
                    "PUT",
                    "/put",
                    jsonBody,
                    null,
                    jsonHeaders,
                    "UTF-8")
            .addRequest("DELETE Request",
                    baseUrl,
                    "DELETE",
                    "/delete",
                    null,
                    null,
                    commonHeaders,
                    "UTF-8")
            .addRequest("PATCH Request",
                    baseUrl,
                    "PATCH",
                    "/patch",
                    jsonBody,
                    null,
                    jsonHeaders,
                    "UTF-8")
            .addRequest("POST Multipart Form-Data",
                    baseUrl,
                    "POST",
                    "/post",
                    multipartBody, // Use a Map for multipart
                    null,
                    jsonHeaders,
                    "UTF-8")

    log.info("Added ${sampler.getRequestCount()} requests to the queue. Executing...")

    // Execute all requests
    def results = sampler.executeRequests()

    // --- Process Results ---
    log.info("Execution finished. Processing ${results.size()} results.")
    def successfulRequests = 0
    def failedRequests = 0

    results.eachWithIndex { result, i ->
        def requestNum = i + 1
        // Store results in JMeter variables for further use (e.g., in assertions)
        vars.put("request_${requestNum}_label", result.getSampleLabel())
        vars.put("request_${requestNum}_code", result.getResponseCode())
        vars.put("request_${requestNum}_success", result.isSuccessful().toString())
        vars.put("request_${requestNum}_response", result.getResponseDataAsString())

        if (result.isSuccessful()) {
            successfulRequests++
            log.info("Request #${requestNum} '${result.getSampleLabel()}' SUCCEEDED with code: ${result.getResponseCode()}")
        } else {
            failedRequests++
            log.error("Request #${requestNum} '${result.getSampleLabel()}' FAILED with code: ${result.getResponseCode()}. Response: ${result.getResponseMessage()}")
        }
    }

    // Set parent sampler result based on the outcome of dynamic requests
    if (failedRequests > 0) {
        SampleResult.setSuccessful(false)
        SampleResult.setResponseMessage("Execution failed for ${failedRequests} out of ${results.size()} requests.")
    } else {
        SampleResult.setSuccessful(true)
        SampleResult.setResponseMessage("All ${results.size()} requests executed successfully.")
    }

} catch (Exception e) {
    log.error("An error occurred during dynamic HTTP sampling", e)
    SampleResult.setSuccessful(false)
    SampleResult.setResponseMessage(e.getMessage())
}