# TV input and sheets

Rules for what the TV asks of the person holding the remote. A new TV feature follows them.

## Typing

On TV you type only to get in or to find something:

- the server address,
- the sign-in,
- search.

Anything another person will read is written on the phone, from a code the TV shows. Replying to an
issue works this way, and so does reporting one: from a request or from a title, the TV shows a QR
code (`TvReportOnPhoneStep`) written with `TitleReportLinks.write`. The code carries the server's id
and the TV's own address, and no credential or token.

No `TvTextField` is left on TV outside setup and sign-in. A feature that seems to need one hands off
to the phone instead.

Where there is no web address to write a code for, the row that would show the code is not offered.

## Which version a title's report names

A title with both versions in the library is reported as the standard one, as the phone's report is.
A title with only a 4K copy in the library is reported as 4K, and the code page says so. A code
parses back to the title, its type and its version (`TitleReportLinks.parse`).

## Close rows

Back closes every sheet, so a sheet does not end in a Close row. The exception is a sheet with nothing
else that can take focus, such as a status sheet with no request to open and nothing to do, or a
loading page. Cancel in a question is an answer, not a Close row, and stays.

If the rows of such a sheet change while it is open, focus is never lost: it moves to the first row.

## One header for the sheet the primary opens

The request sheet and the status sheet start with the same header (`TvTitleSheetHeader`): the server's
icon and name, the title and its meta line. Pages inside a sheet keep their back line and their own
title. The header never takes focus, and its height does not change as the server's name and icon load.
