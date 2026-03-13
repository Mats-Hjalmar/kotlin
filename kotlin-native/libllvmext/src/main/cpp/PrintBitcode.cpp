// Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language
// contributors. Use of this source code is governed by the Apache 2.0 license
// that can be found in the license/LICENSE.txt file.

// NOTE: This file is a stripped down version of StandardInstrumentations.cpp.
// The original license follows:
//
// Part of the LLVM Project, under the Apache License v2.0 with LLVM Exceptions.
// See https://llvm.org/LICENSE.txt for license information.
// SPDX-License-Identifier: Apache-2.0 WITH LLVM-exception

#include "PrintBitcode.h"

#include "llvm/ADT/Any.h"
#include "llvm/ADT/STLExtras.h"
#include "llvm/ADT/SmallString.h"
#include "llvm/Analysis/LazyCallGraph.h"
#include "llvm/Analysis/LoopInfo.h"
#include "llvm/CodeGen/MachineFunction.h"
#include "llvm/IR/Function.h"
#include "llvm/IR/Module.h"
#include "llvm/Support/FileSystem.h"
#include "llvm/Support/FormatVariadic.h"
#include "llvm/Support/NativeFormatting.h"
#include "llvm/Support/Path.h"
#include "llvm/Support/xxhash.h"

using namespace llvm;
using namespace llvm::kotlin;

namespace {

template <typename IRUnitT> static const IRUnitT *unwrapIR(Any IR) {
  const IRUnitT **IRPtr = llvm::any_cast<const IRUnitT *>(&IR);
  return IRPtr ? *IRPtr : nullptr;
}

/// Extract Module out of \p IR unit. May return nullptr if \p IR does not match
/// certain global filters. Will never return nullptr if \p Force is true.
const Module *unwrapModule(Any IR, bool Force = false) {
  if (const auto *M = unwrapIR<Module>(IR))
    return M;

  if (const auto *F = unwrapIR<Function>(IR)) {
    return F->getParent();
  }

  if (const auto *C = unwrapIR<LazyCallGraph::SCC>(IR)) {
    for (const LazyCallGraph::Node &N : *C) {
      const Function &F = N.getFunction();
      if (Force || !F.isDeclaration()) {
        return F.getParent();
      }
    }
    return nullptr;
  }

  if (const auto *L = unwrapIR<Loop>(IR)) {
    const Function *F = L->getHeader()->getParent();
    return F->getParent();
  }

  if (const auto *MF = unwrapIR<MachineFunction>(IR)) {
    return MF->getFunction().getParent();
  }

  llvm_unreachable("Unknown IR unit");
}

void printIR(raw_ostream &OS, const Function *F) { OS << *F; }

void printIR(raw_ostream &OS, const Module *M) { M->print(OS, nullptr); }

void printIR(raw_ostream &OS, const LazyCallGraph::SCC *C) {
  for (const LazyCallGraph::Node &N : *C) {
    const Function &F = N.getFunction();
    if (!F.isDeclaration()) {
      F.print(OS);
    }
  }
}

void printIR(raw_ostream &OS, const Loop *L) {
  printLoop(const_cast<Loop &>(*L), OS);
}

void printIR(raw_ostream &OS, const MachineFunction *MF) { MF->print(OS); }

std::string getIRName(Any IR) {
  if (unwrapIR<Module>(IR))
    return "[module]";

  if (const auto *F = unwrapIR<Function>(IR))
    return F->getName().str();

  if (const auto *C = unwrapIR<LazyCallGraph::SCC>(IR))
    return C->getName();

  if (const auto *L = unwrapIR<Loop>(IR))
    return "loop %" + L->getName().str() + " in function " +
           L->getHeader()->getParent()->getName().str();

  if (const auto *MF = unwrapIR<MachineFunction>(IR))
    return MF->getName().str();

  llvm_unreachable("Unknown wrapped IR type");
}

/// Generic IR-printing helper that unpacks a pointer to IRUnit wrapped into
/// Any and does actual print job.
void unwrapAndPrint(raw_ostream &OS, Any IR) {
  if (const auto *M = unwrapIR<Module>(IR)) {
    printIR(OS, M);
    return;
  }

  if (const auto *F = unwrapIR<Function>(IR)) {
    printIR(OS, F);
    return;
  }

  if (const auto *C = unwrapIR<LazyCallGraph::SCC>(IR)) {
    printIR(OS, C);
    return;
  }

  if (const auto *L = unwrapIR<Loop>(IR)) {
    printIR(OS, L);
    return;
  }

  if (const auto *MF = unwrapIR<MachineFunction>(IR)) {
    printIR(OS, MF);
    return;
  }
  llvm_unreachable("Unknown wrapped IR type");
}

// Return true when this is a pass for which changes should be ignored
bool isIgnored(StringRef PassID) {
  return isSpecialPass(PassID,
                       {"PassManager", "PassAdaptor", "AnalysisManagerProxy",
                        "DevirtSCCRepeatedPass", "ModuleInlinerWrapperPass",
                        "VerifierPass", "PrintModulePass", "PrintMIRPass",
                        "PrintMIRPreparePass"});
}

} // namespace

void PrintBitcodeInstrumentation::setup(StringRef SaveIRAfter,
                                        StringRef SaveIRAfterDirectory) {
  IRDumpDirectory = SaveIRAfterDirectory;
  while (!SaveIRAfter.empty()) {
    auto [X, XS] = SaveIRAfter.split(",");
    SaveIRAfter = XS;
    if (!X.empty()) {
      IRDumpPasses.push_back(X.str());
    }
  }
}

PrintBitcodeInstrumentation::~PrintBitcodeInstrumentation() {
  assert(PassRunDescriptorStack.empty() &&
         "PassRunDescriptorStack is not empty at exit");
}

static void writeIRFileDisplayName(raw_ostream &ResultStream, Any IR) {
  const Module *M = unwrapModule(IR, /*Force=*/true);
  assert(M && "should have unwrapped module");
  uint64_t NameHash = xxh3_64bits(M->getName());
  unsigned MaxHashWidth = sizeof(uint64_t) * 2;
  write_hex(ResultStream, NameHash, HexPrintStyle::Lower, MaxHashWidth);
  if (unwrapIR<Module>(IR)) {
    ResultStream << "-module";
  } else if (const auto *F = unwrapIR<Function>(IR)) {
    ResultStream << "-function-";
    auto FunctionNameHash = xxh3_64bits(F->getName());
    write_hex(ResultStream, FunctionNameHash, HexPrintStyle::Lower,
              MaxHashWidth);
  } else if (const auto *C = unwrapIR<LazyCallGraph::SCC>(IR)) {
    ResultStream << "-scc-";
    auto SCCNameHash = xxh3_64bits(C->getName());
    write_hex(ResultStream, SCCNameHash, HexPrintStyle::Lower, MaxHashWidth);
  } else if (const auto *L = unwrapIR<Loop>(IR)) {
    ResultStream << "-loop-";
    auto LoopNameHash = xxh3_64bits(L->getName());
    write_hex(ResultStream, LoopNameHash, HexPrintStyle::Lower, MaxHashWidth);
  } else if (const auto *MF = unwrapIR<MachineFunction>(IR)) {
    ResultStream << "-machine-function-";
    auto MachineFunctionNameHash = xxh3_64bits(MF->getName());
    write_hex(ResultStream, MachineFunctionNameHash, HexPrintStyle::Lower,
              MaxHashWidth);
  } else {
    llvm_unreachable("Unknown wrapped IR type");
  }
}

static std::string getIRFileDisplayName(Any IR) {
  std::string Result;
  raw_string_ostream ResultStream(Result);
  writeIRFileDisplayName(ResultStream, IR);
  return Result;
}

StringRef
PrintBitcodeInstrumentation::getFileSuffix(IRDumpFileSuffixType Type) {
  static constexpr std::array FileSuffixes = {"-after.ll", "-invalidated.ll"};
  return FileSuffixes[static_cast<size_t>(Type)];
}

std::string PrintBitcodeInstrumentation::fetchDumpFilename(
    StringRef PassName, StringRef IRFileDisplayName, unsigned PassNumber,
    IRDumpFileSuffixType SuffixType) {
  assert(!IRDumpDirectory.empty() &&
         "The flag -ir-dump-directory must be passed to dump IR to files");

  SmallString<64> Filename;
  raw_svector_ostream FilenameStream(Filename);
  FilenameStream << PassNumber;
  FilenameStream << '-' << IRFileDisplayName << '-';
  FilenameStream << PassName;
  FilenameStream << getFileSuffix(SuffixType);

  SmallString<128> ResultPath;
  sys::path::append(ResultPath, IRDumpDirectory, Filename);
  return std::string(ResultPath);
}

void PrintBitcodeInstrumentation::pushPassRunDescriptor(StringRef PassID,
                                                        Any IR,
                                                        unsigned PassNumber) {
  const Module *M = unwrapModule(IR);
  PassRunDescriptorStack.emplace_back(M, PassNumber, getIRFileDisplayName(IR),
                                      getIRName(IR), PassID);
}

PrintBitcodeInstrumentation::PassRunDescriptor
PrintBitcodeInstrumentation::popPassRunDescriptor(StringRef PassID) {
  assert(!PassRunDescriptorStack.empty() && "empty PassRunDescriptorStack");
  PassRunDescriptor Descriptor = PassRunDescriptorStack.pop_back_val();
  assert(Descriptor.PassID == PassID && "malformed PassRunDescriptorStack");
  return Descriptor;
}

// Callers are responsible for closing the returned file descriptor
static int prepareDumpIRFileDescriptor(const StringRef DumpIRFilename) {
  std::error_code EC;
  int Result = 0;
  EC = sys::fs::openFile(DumpIRFilename, Result, sys::fs::CD_OpenAlways,
                         sys::fs::FA_Write, sys::fs::OF_Text);
  if (EC)
    report_fatal_error(Twine("Failed to open ") + DumpIRFilename + ": " +
                       EC.message());
  return Result;
}

void PrintBitcodeInstrumentation::handleBeforePass(StringRef PassID, Any IR) {
  if (isIgnored(PassID))
    return;

  // Saving Module for AfterPassInvalidated operations.
  // Note: here we rely on a fact that we do not change modules while
  // traversing the pipeline, so the latest captured module is good
  // for all print operations that has not happen yet.
  if (shouldPrintAfterPass(PassID)) {
    pushPassRunDescriptor(PassID, IR, CurrentPassNumber);
  }

  ++CurrentPassNumber;
}

void PrintBitcodeInstrumentation::printAfterPass(StringRef PassID,
                                                 std::optional<Any> IR) {
  if (isIgnored(PassID))
    return;

  if (!shouldPrintAfterPass(PassID))
    return;

  auto [M, PassNumber, IRFileDisplayName, IRName, StoredPassID] =
      popPassRunDescriptor(PassID);
  assert(StoredPassID == PassID && "mismatched PassID");

  bool IsInvalidated = !IR.has_value();

  // Additional filtering (e.g. -filter-print-func) can lead to module
  // printing being skipped.
  if ((IsInvalidated ? !M : false) || !shouldPrintAfterPass(PassID))
    return;

  auto WriteIRToStream = [&](raw_ostream &Stream, const Module *M,
                             const StringRef IRName) {
    Stream << formatv("; *** IR Dump After {0} on {1}{2} ***\n", PassID, IRName,
                      IsInvalidated ? " (invalidated)" : "");
    if (IsInvalidated) {
      printIR(Stream, M);
    } else {
      unwrapAndPrint(Stream, *IR);
    }
  };

  assert(!DumpIRFilename.empty() && "DumpIRFilename must not be empty and "
                                    "should be set in printBeforePass");
  std::string DumpIRFilename =
      IsInvalidated
          ? fetchDumpFilename(PassID, IRFileDisplayName, PassNumber,
                              IRDumpFileSuffixType::Invalidated)
          : fetchDumpFilename(PassID, getIRFileDisplayName(*IR),
                              CurrentPassNumber, IRDumpFileSuffixType::After);
  llvm::raw_fd_ostream DumpIRFileStream{
      prepareDumpIRFileDescriptor(DumpIRFilename),
      /*shouldClose=*/true};
  WriteIRToStream(DumpIRFileStream, M, IRName);
}

bool PrintBitcodeInstrumentation::shouldPrintAfterPass(StringRef PassID) {
  // Support both pass names (like normal `-print-after` option) and pass ids
  // (which we report in pass profile)
  return is_contained(IRDumpPasses, PassID) ||
         is_contained(IRDumpPasses, PIC->getPassNameForClassName(PassID));
}

void PrintBitcodeInstrumentation::registerCallbacks(
    PassInstrumentationCallbacks &PIC) {
  this->PIC = &PIC;
  if (IRDumpPasses.empty())
    return;

  // BeforePass callback is not just for printing, it also saves a Module
  // for later use in AfterPassInvalidated and keeps tracks of the
  // CurrentPassNumber.
  PIC.registerBeforeNonSkippedPassCallback(
      [this](StringRef P, Any IR) { this->handleBeforePass(P, IR); });

  PIC.registerAfterPassCallback(
      [this](StringRef P, Any IR, const PreservedAnalyses &) {
        this->printAfterPass(P, IR);
      });
  PIC.registerAfterPassInvalidatedCallback(
      [this](StringRef P, const PreservedAnalyses &) {
        this->printAfterPass(P, std::nullopt);
      });
}
