import readline from 'node:readline/promises';
import { stdin as input, stdout as output } from 'node:process';
import { openDatabase } from './db.js';
import { hashPassword, requireNonBlank, validateEmail, validatePassword } from './security.js';

async function main() {
  const args = process.argv.slice(2);
  const getArg = (flag) => {
    const idx = args.indexOf(flag);
    return idx >= 0 && idx + 1 < args.length ? args[idx + 1] : null;
  };

  let fullName = getArg('--name');
  let email = getArg('--email');
  let password = getArg('--password');

  if (!fullName || !email || !password) {
    const rl = readline.createInterface({ input, output });
    try {
      fullName = fullName || (await rl.question('Admin Full Name: '));
      email = email || (await rl.question('Admin Email: '));
      password = password || (await rl.question('Admin Password (min 6 chars): '));
    } finally {
      rl.close();
    }
  }

  const validName = requireNonBlank(fullName, 'Full name', 100);
  const validEmail = validateEmail(email);
  const validPassword = validatePassword(password);

  const db = openDatabase();
  try {
    const existing = db.prepare('SELECT user_id FROM users WHERE email = ?').get(validEmail);
    if (existing) {
      console.error(`Error: Account with email '${validEmail}' already exists.`);
      process.exitCode = 1;
      return;
    }

    db.prepare(
      `INSERT INTO users (full_name, email, password_hash, address, role, is_active)
       VALUES (?, ?, ?, 'Headquarters', 'ADMIN', 1)`
    ).run(validName, validEmail, hashPassword(validPassword));

    console.log(`Admin account created successfully for ${validEmail}.`);
  } finally {
    db.close();
  }
}

main().catch((err) => {
  console.error('Failed to create admin:', err.message);
  process.exitCode = 1;
});
