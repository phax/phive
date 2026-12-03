<?xml version="1.0" encoding="UTF-8"?>
<!--

    Copyright (C) 2023-2026 Philip Helger (www.helger.com)
    philip[at]helger[dot]com

    Licensed under the Apache License, Version 2.0 (the "License");
    you may not use this file except in compliance with the License.
    You may obtain a copy of the License at

            http://www.apache.org/licenses/LICENSE-2.0

    Unless required by applicable law or agreed to in writing, software
    distributed under the License is distributed on an "AS IS" BASIS,
    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
    See the License for the specific language governing permissions and
    limitations under the License.

-->
<schema xmlns="http://purl.oclc.org/dsdl/schematron" queryBinding="xslt2">
    <ns prefix="xs" uri="http://www.w3.org/2001/XMLSchema" />
    <pattern>
        <!-- Asia/Riyadh has no daylight saving time, so the offset is always +03:00 -->
        <rule context="/*">
            <assert id="TZ-01" test="implicit-timezone() eq xs:dayTimeDuration('PT3H')">The implicit time zone is not +03:00</assert>
            <assert id="TZ-02" test="ends-with(string(current-date()), '+03:00')">The current date is not in +03:00</assert>
        </rule>
    </pattern>
</schema>
