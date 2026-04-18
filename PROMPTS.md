<!-- # AI-Assisted Development Log


> "Confirm the upsert SQL syntax for MySQL 5.7. The 8.0 row-alias form won't
> work, right?"

> "How should I detect a header row that may not be in row 1 and may contain
> merged cells? 
>"What does the UI actually need to render? Work backwards from the template > what fields must the result object expose?"
>"How do I read a cell's value as a string, regardless of whether it's >actually a string, a number, a date, or a formula? Is DataFormatter the >right tool?"
>"If a cell contains a formula, does getStringCellValue() return the formula >or the result? How do I force it to evaluate?"
>"What does POI do with merged cells by default? If I have A1:B1 merged with >value 'SKU', what does row.getCell(1).getStringCellValue() return for B1?"
>"What's the cleanest way to normalize strings for header matching? >Lowercase + trim + collapse whitespace, or something stricter?"
"If I match headers by name, how do I handle the case where two different columns normalize to the same header? Error out, or take the first?"
"Should I catch DataAccessException in the service and convert it to a user-friendly error, or let it propagate to a @ControllerAdvice exception handler? Which is idiomatic Spring?"
"How do I compare an enum value in Thymeleaf? I have a RowError.Kind and want different styling for MISSING_DATA vs. IMPROPER_FORMAT."
"What's the cleanest way to hand error messages back to the upload form — flash attributes, model attributes, query params?"
"How do I simulate merged cells in a test workbook? Is addMergedRegion(new CellRangeAddress(...)) enough, or do I have to also populate cells inside the range?"
"What's the Spring Boot pattern for an integration test that posts a multipart file to an endpoint? MockMvc.multipart() or TestRestTemplate?" -->