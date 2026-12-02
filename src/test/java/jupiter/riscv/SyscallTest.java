/*
Copyright (C) 2018-2019 Andres Castellanos

This program is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

This program is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
GNU General Public License for more details.

You should have received a copy of the GNU General Public License
along with this program.  If not, see <https://www.gnu.org/licenses/>
*/

package jupiter.riscv;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Random;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jupiter.Flags;
import jupiter.Globals;
import jupiter.exc.SimulationException;
import jupiter.sim.Loader;
import jupiter.sim.State;
import jupiter.utils.Data;
import jupiter.utils.IO;
import jupiter.utils.io.CLIConsoleInput;
import jupiter.utils.io.CLIConsoleOutput;
import jupiter.utils.io.Input;
import jupiter.utils.io.Output;


/** jupiter.riscv.Syscall float ecall tests. */
public class SyscallTest {

  private Input originalStdin;
  private Output originalStdout;
  private boolean originalExitFlag;
  private boolean originalPrintFlag;

  @BeforeEach
  void saveEnvironment() {
    originalStdin = IO.stdin();
    originalStdout = IO.stdout();
    originalExitFlag = Flags.EXIT;
    originalPrintFlag = Globals.PRINT;
  }

  @AfterEach
  void restoreEnvironment() {
    IO.setStdin(originalStdin);
    IO.setStdout(originalStdout);
    Flags.EXIT = originalExitFlag;
    Globals.PRINT = originalPrintFlag;
    Globals.globl.reset();
    Globals.local.clear();
  }

  private String capturePrintFloat(State state) throws SimulationException {
    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    IO.setStdout(new CLIConsoleOutput(new PrintStream(baos, true, StandardCharsets.UTF_8)));
    state.xregfile().setRegister("a0", 2);
    Syscall.handler(state);
    return baos.toString(StandardCharsets.UTF_8);
  }

  @Test
  void testPrintFloat() throws SimulationException {
    State state = new State();
    float[] values = {
      3.1416f, 0.0f, -0.0f, 1.0f, -1.5f, 1e-4f, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY
    };
    for (float value : values) {
      state.fregfile().setRegister("fa0", value);
      assertEquals(Float.toString(value), capturePrintFloat(state));
    }
    // Verify raw IEEE-754 bits in fa0 are interpreted as float bits, not int-cast to float
    state.fregfile().setRegister("fa0", Float.floatToRawIntBits(3.1416f));
    assertEquals("3.1416", capturePrintFloat(state));
  }

  @Test
  void testReadFloat() throws SimulationException {
    State state = new State();
    IO.setStdin(new CLIConsoleInput(new ByteArrayInputStream(("3.1416" + Data.EOL).getBytes(StandardCharsets.UTF_8))));
    state.xregfile().setRegister("a0", 6);
    Syscall.handler(state);
    assertEquals(3.1416f, state.fregfile().getRegisterFloat("fa0"));
    assertEquals("3.1416", capturePrintFloat(state));

    IO.setStdin(new CLIConsoleInput(new ByteArrayInputStream(("not_a_float" + Data.EOL).getBytes(StandardCharsets.UTF_8))));
    state.xregfile().setRegister("a0", 6);
    assertThrows(SimulationException.class, () -> Syscall.handler(state));
  }

  @Test
  void testRandFloat() throws SimulationException {
    State state = new State();
    int seed = 123;
    state.xregfile().setRegister("a0", 25);
    state.xregfile().setRegister("a1", seed);
    Syscall.handler(state);

    state.xregfile().setRegister("a0", 28);
    Syscall.handler(state);

    float expected = new Random(seed).nextFloat();
    float actual = state.fregfile().getRegisterFloat("fa0");
    assertEquals(expected, actual);
    assertTrue(actual >= 0.0f && actual < 1.0f);
    assertEquals(Float.toString(expected), capturePrintFloat(state));
  }

  @Test
  void testPrintFloatFromAssembly(@TempDir Path tempDir) throws Exception {
    Path asm = tempDir.resolve("print_float.s");
    String source =
        String.join(
            "\n",
            ".globl __start",
            ".rodata",
            "  PI: .float 3.1416",
            ".text",
            "__start:",
            "  li a0, 2",
            "  la t0, PI",
            "  flw fa0, 0(t0)",
            "  ecall",
            "  li a0, 10",
            "  ecall");
    Files.writeString(asm, source, StandardCharsets.UTF_8);

    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    IO.setStdout(new CLIConsoleOutput(new PrintStream(baos, true, StandardCharsets.UTF_8)));
    Flags.EXIT = false;
    Globals.globl.reset();
    Globals.local.clear();

    ArrayList<File> files = new ArrayList<>();
    files.add(asm.toFile());
    RuntimeException exit = assertThrows(RuntimeException.class, () -> Loader.load(files));
    assertEquals("Jupiter(0)", exit.getMessage());
    assertTrue(baos.toString(StandardCharsets.UTF_8).startsWith("3.1416"));
  }

}
