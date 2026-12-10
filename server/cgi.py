"""A tiny FieldStorage stand-in for the parts badges.py uses.

Python 3.13 removed the stdlib cgi module; the badge service only ever
called getfirst() on text fields and read a file upload, so that is all
this provides, for both urlencoded and multipart bodies.
"""

import io
from email.parser import BytesParser
from urllib.parse import parse_qs


class _Field:
    def __init__(self, value, filename=None, data=None):
        self.value = value
        self.filename = filename
        self.file = io.BytesIO(data if data is not None else value.encode("utf-8", "replace"))


class FieldStorage:
    def __init__(self, fp=None, headers=None, environ=None, **kwargs):
        self._fields = {}
        headers = headers or {}
        environ = environ or {}
        ctype = environ.get("CONTENT_TYPE") or headers.get("Content-Type", "")
        try:
            length = int(headers.get("Content-Length") or environ.get("CONTENT_LENGTH") or 0)
        except ValueError:
            length = 0
        body = fp.read(length) if (fp is not None and length > 0) else b""
        if "multipart/form-data" in ctype:
            self._multipart(body, ctype)
        elif body:
            parsed = parse_qs(body.decode("utf-8", "replace"), keep_blank_values=True)
            for name, values in parsed.items():
                self._fields[name] = [_Field(v) for v in values]

    def _multipart(self, body, ctype):
        head = ("Content-Type: " + ctype + "\r\nMIME-Version: 1.0\r\n\r\n").encode()
        message = BytesParser().parsebytes(head + body)
        if not message.is_multipart():
            return
        for part in message.walk():
            if part.is_multipart():
                continue
            params = part.get_params(header="content-disposition") or []
            attrs = {k.lower(): v for k, v in params if k.lower() in ("name", "filename")}
            name = attrs.get("name")
            if not name:
                continue
            payload = part.get_payload(decode=True) or b""
            value = payload.decode("utf-8", "replace")
            self._fields.setdefault(name, []).append(
                _Field(value, filename=attrs.get("filename"), data=payload))

    def getfirst(self, name, default=None):
        fields = self._fields.get(name)
        return fields[0].value if fields else default

    def getvalue(self, name, default=None):
        value = self.getfirst(name)
        return default if value is None else value

    def __getitem__(self, name):
        return self._fields[name][0]

    def __contains__(self, name):
        return name in self._fields
