# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

PHIVE (Philip Helger Integrative Validation Engine) is a generic business document validation engine. It validates XML documents through a layered "Validation Pyramid" approach using XML Schema (XSD) and Schematron rules. Originally built for Peppol, it now supports many document types.

## Build Commands

```bash
mvn install                    # Build and install all modules
mvn test                       # Run all tests
mvn test -pl phive-xml         # Run tests for a single module
mvn test -pl phive-api -Dtest=ValidationResultListTest  # Run a single test class
```

Requires Java 21+ (since 13.0.0; ph-schematron 11 and phoxtrot need it) and Maven 3.9+. Tested on Java 21 and 25 (CI matrix). The 12.x line (Java 17, ph-schematron 10) lives on `master`; 13.0.0 is prepared on the branch `v13`.

## Module Architecture

Maven modules, layered bottom-up:

- **phive-bom** — Maven Bill of Materials managing the versions of all phive artefacts (no code; keep its `dependencyManagement` in sync when adding a module)
- **phive-api** — Core interfaces and types: `IValidationSource`, `IValidationExecutor`, `IValidationArtefact`, `ValidationResult`, `ValidationResultList`, `ValidationExecutorSetRegistry`, `VESID`
- **phive-xml** — XML-specific validation executors: `ValidationExecutorXSD`, `ValidationExecutorSchematron`, and `ValidationExecutorPartial` (applies any wrapped executor on XPath-selected parts of a document, e.g. the payload of an SBDH envelope; `XPathExpression` is not thread-safe per its Javadoc, so `XSDPartialContext` and the prerequisite of `ValidationExecutorPartial` store the XPath as String plus `NamespaceContext` and compile a new `XPathExpression` per evaluation (`XSDPartialContext.evaluateNodeSet`); the `XPathExpression` based API of 12.3/12.4 was removed in 13.0.0. No concurrency test - the JDK implementation (`XPathExpressionImpl`, a new `XPathContext` per call) does not show the race, so it cannot be reproduced). Supports the Schematron validation types `SCHEMATRON_PURE_XPATH2`, `SCHEMATRON_PURE_XSLT1/2/3`, `SCHEMATRON_SCH_ISO_XSLT2`, `SCHEMATRON_SCHXSLT1_XSLT1` (query binding `xslt` only), `SCHEMATRON_SCHXSLT1_XSLT2`, `SCHEMATRON_SCHXSLT2_XSLT3`, `SCHEMATRON_XSLT2` and `SCHEMATRON_OIOUBL` (dispatch in `ValidationExecutorSchematron._createSchematronResource`, ph-schematron calls in `SchematronResourceCreators`; `isPhaseSupported`, `isParameterSupported`, `isXsltProcessorSupported` and `isTimeZoneSupported` must be kept in sync with it). `setTimeZone (ZoneId)` (13.0.0, issue #44) is passed as `Clock.system (zone)` to the `clock` builder method of the ph-schematron 11.1.0 resources (all XSLT based types, not pure XPath); ph-schematron reads it once per validation, its offset becomes the implicit time zone, and it is not part of the ph-schematron cache key. The XSLT based types run on a selectable XSLT processor (`setXsltProcessor`, Saxon if none is set - `DEFAULT_XSLT_PROCESSOR_ID`); as `phive-xml` has both `ph-schematron-saxon` and `ph-schematron-phoxtrot` on the class path, the processor must always be passed explicitly to the ph-schematron builders, otherwise they throw. Equality of executors compares the processor ID. `InMemoryZipContent` (`.xml.zip`) reads a ZIP into memory with limits and unified paths (leading `/`, `/` separator); `DefaultVESLoaderXSD` uses it. `SchematronZipResolver` resolves a Schematron in a ZIP into one preprocessed `PSSchema`, with includes only from the ZIP entries (needs `ISchematronIncludeResolver.getResolvedSchematronResource (String, IReadableResource)` from ph-schematron 10.3.4)
- **phive-result** — Result serialization to JSON (`PhiveJsonHelper`) and XML (`PhiveXMLHelper`)
- **phive-result-html** / **phive-result-pdf** — Human readable reports (`PhiveHtmlHelper`, `PhivePdfHelper`) with the same layout. Both depend only on `phive-api` and share the labels `EPhiveResultLabel` (`phive-api`, package `.api.result.label`; `EPhiveHtmlLabel` was removed in 13.0.0). The PDF uses ph-pdf-layout with embedded fonts (Open Sans, Kurinto Mono with the `hhea` line height) so that PDF/A works; `pdfcompare` is excluded from ph-pdf-layout. Styling is changed in a subclass (`getPreloadFont`, `getColor`, `getFontSpec`, the `create...` methods). Tests check every PDF/A level and PDF/UA with veraPDF and write the PDFs to `target/pdf`. The optional "Source Document" section shows a `ValidationSourceDocument` (`phive-api`, package `.api.result`): file name, MIME type, description, size and SHA-256 hash, plus only a reference (`IHasInputStream`, readable multiple times) to the content - never the bytes themselves, to keep memory low for large files. `PhivePdfHelper` reads that content only in `createPageLayout` to embed it on PDF/A-3. `ValidationSourceDocument.createFromValidationSource` uses `IValidationSource.getOriginalContent` (13.0.0), which is `null` for partial and DOM based sources, because a hash over a serialised DOM does not match the original document
- **phive-ves-model** — VES (Validation Execution Set) XML data model with JAXB-generated classes (generated from `src/main/resources/schemas/`; a `schematron` element with a `partial` child (`DefaultVESLoaderSchematron`) and the `partialRequires` elements (`VESLoader`/`LoadedVES`, executed after `requires`; only `partialRequires` has `namespaces` since RC8 - `VesPartialRequiresType` no longer extends `VesRequiresType`, and `RequiredVES.getNamespaceContext` is empty for `requires`) are mapped onto `ValidationExecutorPartial`. The `precondition` of an `xsd` element (with its own `namespaces`, since RC8) becomes the prerequisite XPath of `ValidationExecutorXSD` (`DefaultVESLoaderXSD`); like the Schematron one it is stored as a String plus namespace context, because `XPathExpression` is not thread-safe. Only the engines `pure-xpath`, `pure-xslt` (mapped to `SCHEMATRON_PURE_XSLT3`, the default version of ph-schematron), `iso-schematron`, `schxslt-xslt1`, `schxslt`, `schxslt2` are supported for resource type `sch` (`xslt` gives a loading error) (canonical IDs only - aliases accepted by `ESchematronEngine.getFromIDOrNull` like `iso` are rejected, because ph-schematron may change them); others give a loading error. The `schematron/input/option` elements are mapped in `DefaultVESLoaderSchematron._applyInputOptions`: `phase` becomes `ValidationExecutorSchematron.setPhase`, `langCode` is reserved, all others become XSLT parameters (`addParameter`; not for `pure-xpath`). ph-schematron caches a Schematron with parameters only since 10.3.6 (parameters in the cache key). The optional `schematron/xsltProcessor` (RC8; in ph-schematron 11 the pipeline `ESchematronEngine` and the XSLT processor `saxon`/`phoxtrot` are separate) is a requirement: absent means `saxon` (`DefaultVESLoaderSchematron.DEFAULT_XSLT_PROCESSOR`); any processor of `SchematronXsltProcessorRegistry` is accepted and set on the executor, unknown IDs and any value for an engine that is not `isXsltProcessorSelectable` (`pure-xpath`) are loading errors (`_applyXsltProcessor`). The optional `schematron/timeZone` (RC10) is parsed with `ZoneId.of` and set via `setTimeZone` (`_applyTimeZone`); unknown IDs and any value for `pure-xpath` are loading errors. The engines `pure-xslt` and `schxslt-xslt1` and the processor `phoxtrot` are supported since 13.0.0 (RC9, documentation only). The `xsd/catalog` entries (`public` = namespace URI, `system` = system ID normalised via `VESCatalog.getNormalisedSystemID`) must reference resources of type `xsd`; `DefaultVESLoaderXSD._createResourceResolver` answers DTD requests (type `XMLConstants.XML_DTD_NS_URI`) with an empty DTD unless `setLoadExternalDtds (true)` (ph-xml's `SimpleLSResourceResolver` additionally blocks all remote URL schemes by default), then resolves catalog first, then ZIP entries (resource type `zip` only), then the default resolution. This resolver is used for every XSD, also without catalog entries, and the XML Schema is parsed when loading (`_parseSchema`), so read errors become loading errors. Public IDs are deliberately not used: imports and includes never provide one (only DTDs via DOCTYPE do), and an `xs:include` passes the including schema's target namespace, so a `public` entry also catches includes. The `metadata` elements of a VES end up in `LoadedVES.Header.getAllMetadata` (`VESLoader._readMetadata`; keys and values follow the rules of the phoss-smp `SGCustomProperty` names and values (`isValidMetadataKey`/`isValidMetadataValue`), invalid and duplicate keys are loading errors, the reserved `ves-` prefixed keys are loaded like all others and are up to the application); they are not part of `IValidationExecutorSet`. Changes to `ves-1.0.xsd` get a new RC entry in its version history. `phive-ves-engine` test resources `ves/test4` contain a complete VES chain for a Peppol BIS Invoice inside an SBDH)
- **phive-ves-repo** — Repository management extensions integrating with ph-diver
- **phive-ves-engine** — VES execution engine that loads and runs VES definitions

Dependency flow: `phive-api` → `phive-xml` → `phive-result` → `phive-ves-model` → `phive-ves-engine`. `phive-ves-repo` extends `phive-ves-model`.

## Validation Execution Flow

1. Register `ValidationExecutorSet` instances (identified by `VESID`) in a `ValidationExecutorSetRegistry`
2. Create `ValidationSourceXML` from the document to validate
3. Execute via `ValidationExecutionManager` which runs each layer (XSD, then Schematron rules)
4. Collect `ValidationResultList` containing per-layer results
5. Optionally transform results via `PhiveJsonHelper` or `PhiveXMLHelper`

Requirements (`requires` / `partialRequires`) are loaded from the repository first; only if it has no `.ves` for the (pseudo version resolved) VESID, the optional `IVESRequirementResolver` of `VESLoader` may supply an `IValidationExecutorSet` (wrapped via `LoadedVES.createForExecutorSet`, custom error levels applied to Schematron clones). `stopOnError` of a requirement (default `true`) is applied in `LoadedVES._getValidationExecutorsRecursive` by setting "stop on error" on (clones of) all executors of the required VES, so `ValidationExecutionManager` skips the remaining layers.

The pseudo versions `latest-active` / `latest-release-active` select the newest VES whose status `isActivePer` the check date (not deprecated and within the validity period). `VESLoaderPseudoVersionResolver` reads the `deprecated` flag from the JAXB status directly, because `VESStatus1Helper.convert` derives the status type for the current date and reports an expired deprecated VES as `EXPIRED`.

## Key Dependencies

- **ph-commons** (12.9.0) — Core utilities, error handling, collections. `InMemoryZipContent` reads ZIP files with `com.helger.io.zip.ZipWalker`; the limits of `DefaultVESLoaderXSD` are the static `setMaxUnzippedSize` / `setMaxZipEntryCount`
- **ph-schematron** (11.1.0, checkout `../ph-schematron` on `master`; phive 12.x uses 10.x from branch `v10`, checkout `../../git-backport/ph-schematron-v10`) — Schematron validation engines. Build the local checkout with `mvn clean install` - without `clean`, JARs with class files of the Eclipse compiler make javac fail with "invalid class file" (even for JDK classes). `ValidationExecutorSchematron` wraps DOM sources in `SaxonDOMSource` (`ph-schematron-saxon`) so Saxon builds a native tree; a plain `DOMSource` makes sibling-axis rules quadratic in document size (issues #37, #42). The pure XPath engine copies a DOM document into a TinyTree itself since 10.3.5. `ValidationExecutorSchematronNativeTreeTest` checks via `generate-id()` (`w...` = wrapped DOM, `d1e2` = TinyTree) that every engine and source kind uses the native tree
- **ph-diver** (4.5.0) — DVR coordinate handling and repository management
- **JAXB 4.0** — XML binding for VES model

## Documentation

There is no phive wiki (the GitHub wiki has no pages and cannot be cloned). Documentation goes into `README.md` (usage guide and "News and noteworthy") and into the annotations of `ves-1.0.xsd`.

## Conventions

- Java 21 baseline: use `switch` with type patterns for dispatches over types, and `switch` with qualified enum constants (`case EValidationType.SCHEMATRON_XSLT2 ->`) on an `IValidationType` instead of `==` chains
- Test framework is JUnit 4 (not JUnit 5)
- Null-safety annotations from JSpecify and javax.annotation (`@NonNull`, `@Nullable`, `@Nonnegative`, `@Nonempty`)
- JAXB classes in `phive-ves-model` are auto-generated by `ph-jaxb-plugin` — do not edit files under generated source directories
- Package root: `com.helger.phive` (sub-packages: `.api`, `.xml`, `.result`, `.ves.model`, `.ves.repo`, `.ves.engine`)
