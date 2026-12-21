//! Pangoli native Rust core daemon (scaffold).
//!
//! Planned migration target from the PyInstaller bundle (~198 MB) to a tiny
//! native executable (< 5 MB, minimal RAM) handling:
//!   - Local PIN-authenticated loopback IPC
//!   - Global Ctrl+Key hotkey listener
//!   - Persistent correction memory & rules loader
//!   - Win32 Dynamic Island overlay window

use std::env;

fn main() {
    let args: Vec<String> = env::args().collect();
    if args.iter().any(|a| a == "--version") {
        println!("pangoli_core 0.1.0 (rust scaffold)");
        return;
    }
    println!("Pangoli Rust Core scaffold ready. Build with: cargo build --release");
}
