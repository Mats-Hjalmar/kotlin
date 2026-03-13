// Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language
// contributors. Use of this source code is governed by the Apache 2.0 license
// that can be found in the license/LICENSE.txt file.

// NOTE: This file is a stripped down version of StandardInstrumentations.h. The
// original license follows:
//
// Part of the LLVM Project, under the Apache License v2.0 with LLVM Exceptions.
// See https://llvm.org/LICENSE.txt for license information.
// SPDX-License-Identifier: Apache-2.0 WITH LLVM-exception

#pragma once

#include "llvm/IR/PassInstrumentation.h"

namespace llvm::kotlin {

// This class is a simplified copy of `PrintIRInstrumentation` that is
// configured without using command line arguments.
class PrintBitcodeInstrumentation {
public:
  ~PrintBitcodeInstrumentation();

  void setup(StringRef SaveIRAfterPasses, StringRef SaveIRDirectory);

  void registerCallbacks(PassInstrumentationCallbacks &PIC);

private:
  struct PassRunDescriptor {
    const Module *M;
    const unsigned PassNumber;
    const std::string IRFileDisplayName;
    const std::string IRName;
    const StringRef PassID;

    PassRunDescriptor(const Module *M, unsigned PassNumber,
                      std::string &&IRFileDisplayName, std::string &&IRName,
                      const StringRef PassID)
        : M{M}, PassNumber{PassNumber}, IRFileDisplayName(IRFileDisplayName),
          IRName{IRName}, PassID(PassID) {}
  };

  void handleBeforePass(StringRef PassID, Any IR);
  void printAfterPass(StringRef PassID, std::optional<Any> IR);

  bool shouldPrintAfterPass(StringRef PassID);

  void pushPassRunDescriptor(StringRef PassID, Any IR, unsigned PassNumber);
  PassRunDescriptor popPassRunDescriptor(StringRef PassID);

  enum class IRDumpFileSuffixType {
    After,
    Invalidated,
  };

  static StringRef
  getFileSuffix(PrintBitcodeInstrumentation::IRDumpFileSuffixType Type);
  std::string fetchDumpFilename(StringRef PassId, StringRef IRFileDisplayName,
                                unsigned PassNumber,
                                IRDumpFileSuffixType SuffixType);

  PassInstrumentationCallbacks *PIC;
  /// Stack of Pass Run descriptions, enough to print the IR unit after a given
  /// pass.
  SmallVector<PassRunDescriptor, 2> PassRunDescriptorStack;

  /// Used for print-at-pass-number
  unsigned CurrentPassNumber = 0;

  std::vector<std::string> IRDumpPasses;
  std::string IRDumpDirectory;
};

} // namespace llvm::kotlin
