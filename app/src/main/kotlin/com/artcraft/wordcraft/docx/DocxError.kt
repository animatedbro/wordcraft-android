package com.artcraft.wordcraft.docx

sealed class DocxError(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class EncryptedDocument : DocxError(
        "This document is password-protected or encrypted. Remove the password in Microsoft Word to open it here."
    )
    class CorruptedPackage(detail: String, cause: Throwable? = null) : DocxError(
        "Could not open document: $detail", cause
    )
    class MissingDocumentXml : DocxError(
        "This file does not appear to be a valid .docx document (missing word/document.xml)."
    )
    class TooLarge(detail: String) : DocxError(
        "Document exceeds safe memory limits: $detail"
    )
}
