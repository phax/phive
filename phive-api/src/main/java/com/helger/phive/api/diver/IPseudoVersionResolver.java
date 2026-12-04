/*
 * Copyright (C) 2014-2026 Philip Helger (www.helger.com)
 * philip[at]helger[dot]com
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.helger.phive.api.diver;

import java.time.OffsetDateTime;
import java.util.Set;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.diver.api.version.DVRPseudoVersionRegistry;
import com.helger.diver.api.version.IDVRPseudoVersion;
import com.helger.phive.api.config.PhivePseudoVersionRegistrarSPIImpl;

/**
 * Specific pseudo version resolver interface
 *
 * @author Philip Helger
 * @param <RESULTTYPE>
 *        The type to which is resolved
 * @since 9.2.1
 */
public interface IPseudoVersionResolver <RESULTTYPE>
{
  /**
   * Get the element with the oldest (lowest) version number (including snapshots).
   *
   * @param sGroupID
   *        VES Group ID to use. May be <code>null</code>.
   * @param sArtifactID
   *        VES Artefact ID to use. May be <code>null</code>.
   * @param aVersionsToIgnore
   *        An optional set of Version numbers not to consider. This may be used to exclude certain
   *        versions from being returned. May be <code>null</code>.
   * @return <code>null</code> if no matching version was found.
   */
  @Nullable
  RESULTTYPE getOldestVersion (@Nullable String sGroupID,
                               @Nullable String sArtifactID,
                               @Nullable Set <String> aVersionsToIgnore);

  /**
   * Get the element with the oldest (lowest) version number (excluding snapshots).
   *
   * @param sGroupID
   *        VES Group ID to use. May be <code>null</code>.
   * @param sArtifactID
   *        VES Artefact ID to use. May be <code>null</code>.
   * @param aVersionsToIgnore
   *        An optional set of Version numbers not to consider. This may be used to exclude certain
   *        versions from being returned. May be <code>null</code>.
   * @return <code>null</code> if no matching version was found.
   */
  @Nullable
  RESULTTYPE getOldestReleaseVersion (@Nullable String sGroupID,
                                      @Nullable String sArtifactID,
                                      @Nullable Set <String> aVersionsToIgnore);

  /**
   * Get the element with the latest (highest) version number.
   *
   * @param sGroupID
   *        VES Group ID to use. May be <code>null</code>.
   * @param sArtifactID
   *        VES Artefact ID to use. May be <code>null</code>.
   * @param aVersionsToIgnore
   *        An optional set of Version numbers not to consider. This may be used to exclude certain
   *        versions from being returned. May be <code>null</code>.
   * @return <code>null</code> if no matching version was found.
   */
  @Nullable
  RESULTTYPE getLatestVersion (@Nullable String sGroupID,
                               @Nullable String sArtifactID,
                               @Nullable Set <String> aVersionsToIgnore);

  /**
   * Get the element with the latest (highest) version number (excluding snapshots).
   *
   * @param sGroupID
   *        VES Group ID to use. May be <code>null</code>.
   * @param sArtifactID
   *        VES Artefact ID to use. May be <code>null</code>.
   * @param aVersionsToIgnore
   *        An optional set of Version numbers not to consider. This may be used to exclude certain
   *        versions from being returned. May be <code>null</code>.
   * @return <code>null</code> if no matching version was found.
   */
  @Nullable
  RESULTTYPE getLatestReleaseVersion (@Nullable String sGroupID,
                                      @Nullable String sArtifactID,
                                      @Nullable Set <String> aVersionsToIgnore);

  /**
   * Get the element with the latest (highest) version number that has state "active".
   *
   * @param sGroupID
   *        VES Group ID to use. May be <code>null</code>.
   * @param sArtifactID
   *        VES Artefact ID to use. May be <code>null</code>.
   * @param aVersionsToIgnore
   *        An optional set of Version numbers not to consider. This may be used to exclude certain
   *        versions from being returned. May be <code>null</code>.
   * @param aCheckDateTime
   *        The relevant date time for which the status should be checked. May be <code>null</code>.
   * @return <code>null</code> if no matching version was found.
   */
  @Nullable
  RESULTTYPE getLatestActiveVersion (@Nullable String sGroupID,
                                     @Nullable String sArtifactID,
                                     @Nullable Set <String> aVersionsToIgnore,
                                     @Nullable OffsetDateTime aCheckDateTime);

  /**
   * Get the element with the latest (highest) version number that has state "active" (excluding
   * snapshots).
   *
   * @param sGroupID
   *        VES Group ID to use. May be <code>null</code>.
   * @param sArtifactID
   *        VES Artefact ID to use. May be <code>null</code>.
   * @param aVersionsToIgnore
   *        An optional set of Version numbers not to consider. This may be used to exclude certain
   *        versions from being returned. May be <code>null</code>.
   * @param aCheckDateTime
   *        The relevant date time for which the status should be checked. May be <code>null</code>.
   * @return <code>null</code> if no matching version was found.
   */
  @Nullable
  RESULTTYPE getLatestReleaseActiveVersion (@Nullable String sGroupID,
                                            @Nullable String sArtifactID,
                                            @Nullable Set <String> aVersionsToIgnore,
                                            @Nullable OffsetDateTime aCheckDateTime);

  /**
   * Check if a pseudo version is supported by {@link #getOfPseudoVersion}.
   *
   * @param aPseudoVersion
   *        The pseudo version to check. May be <code>null</code>.
   * @return <code>true</code> if it is supported.
   * @since 13.0.0
   */
  static boolean isSupportedPseudoVersion (@Nullable final IDVRPseudoVersion aPseudoVersion)
  {
    return DVRPseudoVersionRegistry.OLDEST.equals (aPseudoVersion) ||
           DVRPseudoVersionRegistry.LATEST.equals (aPseudoVersion) ||
           DVRPseudoVersionRegistry.LATEST_RELEASE.equals (aPseudoVersion) ||
           PhivePseudoVersionRegistrarSPIImpl.LATEST_ACTIVE.equals (aPseudoVersion) ||
           PhivePseudoVersionRegistrarSPIImpl.LATEST_RELEASE_ACTIVE.equals (aPseudoVersion);
  }

  /**
   * Resolve a pseudo version by calling the respective method of this interface. This is the only
   * place that maps the pseudo versions to the methods.
   *
   * @param aPseudoVersion
   *        The pseudo version to resolve. May not be <code>null</code>.
   * @param sGroupID
   *        VES Group ID to use. May be <code>null</code>.
   * @param sArtifactID
   *        VES Artefact ID to use. May be <code>null</code>.
   * @param aVersionsToIgnore
   *        An optional set of versions to ignore. May be <code>null</code>.
   * @param aCheckDateTime
   *        The date and time for the "active" pseudo versions. May be <code>null</code> to use the
   *        current date and time.
   * @return <code>null</code> if the pseudo version is not supported (see
   *         {@link #isSupportedPseudoVersion(IDVRPseudoVersion)}) or if nothing matches.
   * @since 13.0.0
   */
  @Nullable
  default RESULTTYPE getOfPseudoVersion (@NonNull final IDVRPseudoVersion aPseudoVersion,
                                         @Nullable final String sGroupID,
                                         @Nullable final String sArtifactID,
                                         @Nullable final Set <String> aVersionsToIgnore,
                                         @Nullable final OffsetDateTime aCheckDateTime)
  {
    if (DVRPseudoVersionRegistry.OLDEST.equals (aPseudoVersion))
      return getOldestVersion (sGroupID, sArtifactID, aVersionsToIgnore);
    if (DVRPseudoVersionRegistry.LATEST.equals (aPseudoVersion))
      return getLatestVersion (sGroupID, sArtifactID, aVersionsToIgnore);
    if (DVRPseudoVersionRegistry.LATEST_RELEASE.equals (aPseudoVersion))
      return getLatestReleaseVersion (sGroupID, sArtifactID, aVersionsToIgnore);
    if (PhivePseudoVersionRegistrarSPIImpl.LATEST_ACTIVE.equals (aPseudoVersion))
      return getLatestActiveVersion (sGroupID, sArtifactID, aVersionsToIgnore, aCheckDateTime);
    if (PhivePseudoVersionRegistrarSPIImpl.LATEST_RELEASE_ACTIVE.equals (aPseudoVersion))
      return getLatestReleaseActiveVersion (sGroupID, sArtifactID, aVersionsToIgnore, aCheckDateTime);
    return null;
  }
}
