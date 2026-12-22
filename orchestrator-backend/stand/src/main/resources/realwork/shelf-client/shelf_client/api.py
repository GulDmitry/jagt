import json
import urllib.error
import urllib.request

TOKEN_HEADER = "X-Shelf-Token"


class ApiError(Exception):
    pass


class Api:
    def __init__(self, base, token):
        self.base = base.rstrip("/")
        self.token = token

    def call(self, method, path, body=None):
        data = None if body is None else json.dumps(body).encode()
        headers = {TOKEN_HEADER: self.token, "Content-Type": "application/json"}
        request = urllib.request.Request(self.base + path, data=data, method=method, headers=headers)
        try:
            with urllib.request.urlopen(request, timeout=5) as answer:
                return json.load(answer)
        except urllib.error.HTTPError as refused:
            raise ApiError(json.load(refused).get("error", str(refused.code))) from refused
        except urllib.error.URLError as unreachable:
            raise ApiError(f"{self.base} does not answer: {unreachable.reason}") from unreachable

    def version(self):
        return self.call("GET", "/version")["contract"]
