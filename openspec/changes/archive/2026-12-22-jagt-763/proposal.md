## Why

A client that closes the connection while `/state` or an MCP response is written raises `HttpMessageNotWritableException` with a `Broken pipe` or `ClientAbortException` cause; `McpFailures` logs ERROR `state read failed` for a failure that is not jagt's.

## What Changes

- A disconnected-client failure on the MCP surface logs at most DEBUG and answers nothing; every other unexpected failure still logs ERROR `state read failed` with its cause and answers 500.

## Capabilities

### Modified Capabilities

- `debug-reads`: a reader gone mid-response is no failure of jagt.
