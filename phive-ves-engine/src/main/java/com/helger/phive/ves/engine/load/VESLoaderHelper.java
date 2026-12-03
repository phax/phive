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
package com.helger.phive.ves.engine.load;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.string.StringHelper;
import com.helger.diagnostics.error.SingleError;
import com.helger.diagnostics.error.level.EErrorLevel;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.diver.api.version.DVRVersionException;
import com.helger.diver.repo.RepoStorageKeyOfArtefact;
import com.helger.phive.ves.v10.VesErrorLevelType;
import com.helger.phive.ves.v10.VesNamespaceListType;
import com.helger.phive.ves.v10.VesNamespaceType;
import com.helger.phive.ves.v10.VesResourceType;
import com.helger.phive.ves.v10.VesXmlPartialType;
import com.helger.phive.ves.v10.VesXmlPreconditionType;
import com.helger.phive.xml.partial.PartialContext;
import com.helger.phive.xml.prerequisite.XPathPrerequisite;
import com.helger.xml.namespace.MapBasedNamespaceContext;

/**
 * Internal helper methods of the VES loaders to convert parts of the JAXB VES model. All errors are
 * added to the provided error list.
 *
 * @author Philip Helger
 * @since 13.0.0 (was part of {@link VESLoader})
 */
@Immutable
final class VESLoaderHelper
{

  private VESLoaderHelper ()
  {}

  /**
   * Add the namespaces of a VES to the namespace context. A prefix that is already mapped is an
   * error, unless the namespace is marked to overwrite.
   *
   * @param aNamespaces
   *        The namespaces of the VES. May be <code>null</code>.
   * @param aNSCtx
   *        The namespace context to add to. May not be <code>null</code>.
   * @param aErrorList
   *        The error list to be filled. May not be <code>null</code>.
   * @return <code>true</code> if all namespaces were added, <code>false</code> if an error was
   *         added.
   */
  static boolean internalWrapNamespaceList (@Nullable final VesNamespaceListType aNamespaces,
                                            @NonNull final MapBasedNamespaceContext aNSCtx,
                                            @NonNull final ErrorList aErrorList)
  {
    boolean bSuccess = true;
    if (aNamespaces != null)
      for (final VesNamespaceType aNamespace : aNamespaces.getNamespace ())
      {
        final String sPrefix = aNamespace.getPrefix ();
        if (aNamespace.isOverwrite ())
        {
          // Simply overwrite
          aNSCtx.addMapping (sPrefix, aNamespace.getUri ());
        }
        else
        {
          // Error in case it already exists
          if (aNSCtx.getNamespaceURI (sPrefix).length () > 0)
          {
            aErrorList.add (SingleError.builderError ()
                                       .errorText ("The namespace prefix '" +
                                                   sPrefix +
                                                   "' is already mapped in the current namespace context")
                                       .build ());
            bSuccess = false;
          }
          else
            aNSCtx.addMapping (sPrefix, aNamespace.getUri ());
        }
      }
    return bSuccess;
  }

  /**
   * Convert the VES partial definition into a {@link PartialContext}.
   *
   * @param aPartial
   *        The VES partial definition. May not be <code>null</code>.
   * @param aNSCtx
   *        The namespace context of the XPath expression. May not be <code>null</code>.
   * @param aErrorList
   *        The error list to be filled. May not be <code>null</code>.
   * @return <code>null</code> if the definition is invalid
   */
  @Nullable
  static PartialContext internalCreatePartialContext (@NonNull final VesXmlPartialType aPartial,
                                                      @NonNull final MapBasedNamespaceContext aNSCtx,
                                                      @NonNull final ErrorList aErrorList)
  {
    final String sXPath = StringHelper.trim (aPartial.getXpath ());
    if (StringHelper.isEmpty (sXPath))
    {
      aErrorList.add (SingleError.builderError ()
                                 .errorText ("The 'partial' element must contain an XPath expression")
                                 .build ());
      return null;
    }

    try
    {
      return PartialContext.builder ()
                           .xpath (sXPath, aNSCtx)
                           .minNodeCount (aPartial.getMinNodeCount ())
                           .maxNodeCount (aPartial.getMaxNodeCount ())
                           .build ();
    }
    catch (final IllegalArgumentException | IllegalStateException ex)
    {
      aErrorList.add (SingleError.builderError ()
                                 .errorText ("The 'partial' element is invalid: " + ex.getMessage ())
                                 .linkedException (ex)
                                 .build ());
      return null;
    }
  }

  /**
   * Get the XPath expression of a VES precondition.
   *
   * @param aPrecondition
   *        The VES precondition. May not be <code>null</code>.
   * @param aErrorList
   *        The error list to be filled. May not be <code>null</code>.
   * @return <code>null</code> if the precondition type is not supported or the expression is empty
   */
  @Nullable
  private static String _getPreconditionXPath (@NonNull final VesXmlPreconditionType aPrecondition,
                                               @NonNull final ErrorList aErrorList)
  {
    if (!VESLoader.PRECONDITION_TYPE_XPATH.equals (aPrecondition.getType ()))
    {
      aErrorList.add (SingleError.builderError ()
                                 .errorText ("The precondition type '" +
                                             aPrecondition.getType () +
                                             "' is not supported. Only '" +
                                             VESLoader.PRECONDITION_TYPE_XPATH +
                                             "' is supported.")
                                 .build ());
      return null;
    }

    final String ret = StringHelper.trim (aPrecondition.getValue ());
    if (StringHelper.isEmpty (ret))
    {
      aErrorList.add (SingleError.builderError ()
                                 .errorText ("The precondition must contain an XPath expression")
                                 .build ());
      return null;
    }
    return ret;
  }

  /**
   * Create the prerequisite of a VES precondition. The XPath expression is compiled, to detect
   * errors when loading.
   *
   * @param aPrecondition
   *        The VES precondition. May not be <code>null</code>.
   * @param aNSCtx
   *        The namespace context of the XPath expression. May not be <code>null</code>.
   * @param aErrorList
   *        The error list to be filled. May not be <code>null</code>.
   * @return <code>null</code> if the precondition is invalid
   */
  @Nullable
  static XPathPrerequisite internalCreatePrerequisite (@NonNull final VesXmlPreconditionType aPrecondition,
                                                       @NonNull final MapBasedNamespaceContext aNSCtx,
                                                       @NonNull final ErrorList aErrorList)
  {
    final String sXPath = _getPreconditionXPath (aPrecondition, aErrorList);
    if (sXPath == null)
      return null;

    try
    {
      return new XPathPrerequisite (sXPath, aNSCtx);
    }
    catch (final IllegalArgumentException ex)
    {
      aErrorList.add (SingleError.builderError ()
                                 .errorText ("The precondition is invalid: " + ex.getMessage ())
                                 .linkedException (ex)
                                 .build ());
      return null;
    }
  }

  @NonNull
  static EErrorLevel internalWrapErrorLevel (@NonNull final VesErrorLevelType e)
  {
    return switch (e)
    {
      case INFO -> EErrorLevel.INFO;
      case WARN -> EErrorLevel.WARN;
      case ERROR -> EErrorLevel.ERROR;
      default -> throw new IllegalStateException ("Unsupported error level " + e);
    };
  }

  /**
   * Create a VESID from the coordinates of a VES. Invalid coordinates are reported as an error.
   *
   * @param sGroupID
   *        Group ID. May be <code>null</code>.
   * @param sArtifactID
   *        Artifact ID. May be <code>null</code>.
   * @param sVersion
   *        Version. May be <code>null</code>.
   * @param sClassifier
   *        Classifier. May be <code>null</code>.
   * @param sContext
   *        The context for the error message. May not be <code>null</code>.
   * @param aErrorList
   *        The error list to be filled. May not be <code>null</code>.
   * @return <code>null</code> if the coordinates are invalid.
   */
  @Nullable
  static DVRCoordinate internalCreateVESID (@Nullable final String sGroupID,
                                            @Nullable final String sArtifactID,
                                            @Nullable final String sVersion,
                                            @Nullable final String sClassifier,
                                            @NonNull final String sContext,
                                            @NonNull final ErrorList aErrorList)
  {
    try
    {
      return DVRCoordinate.create (sGroupID, sArtifactID, sVersion, sClassifier);
    }
    catch (final DVRVersionException | IllegalArgumentException | NullPointerException ex)
    {
      aErrorList.add (SingleError.builderError ()
                                 .errorText ("The coordinates of the " +
                                             sContext +
                                             " ('" +
                                             sGroupID +
                                             ":" +
                                             sArtifactID +
                                             ":" +
                                             sVersion +
                                             (sClassifier != null ? ":" + sClassifier : "") +
                                             "') are invalid: " +
                                             ex.getMessage ())
                                 .linkedException (ex)
                                 .build ());
      return null;
    }
  }

  @Nullable
  static RepoStorageKeyOfArtefact createRepoStorageKey (@NonNull final VesResourceType aVRT,
                                                        @NonNull final ErrorList aErrorList)
  {
    final DVRCoordinate aCoord = internalCreateVESID (aVRT.getGroupId (),
                                                      aVRT.getArtifactId (),
                                                      aVRT.getVersion (),
                                                      aVRT.getClassifier (),
                                                      "resource",
                                                      aErrorList);
    // File extension must start with a dot
    return aCoord == null ? null : RepoStorageKeyOfArtefact.of (aCoord, "." + aVRT.getType ());
  }
}
