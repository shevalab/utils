# utils

Utils library for different puropses

`TextNumberComparator` implements `java.util.Comparator<String>` and compares
numeric parts by value instead of character-by-character.

Examples:
- `"file2.txt" < "file10.txt"`
- `"v1.2.10" > "v1.2.2"`
- `"010abc" > "2abc"` because `10 > 2`

When numeric values are equal, fewer leading zeros sort first:
- `"1" < "01" < "001"`

At the same position, a digit run sorts before a non-digit run; an exhausted
string sorts before a longer one when equal so far (for example,
`"1.2" < "1.2.1"` and `"a" < "a1"`).

Only ASCII digits `0`-`9` are numeric. Signs (`+`, `-`), decimal points (`.`),
spaces, and non-ASCII digits such as `٣` are plain text; text runs use
`String.compareTo` order. Non-ASCII digits are text, so `"1" < "٣"` while
`"٣" > "a"` in `String` order.

Null inputs are rejected.

StatefulSaxHandler represents a handler for java SAX parser that accepts tree of states as element processors.
Print state, which only prints XML tag information with indent, is an example of the state usage:

```java
    private class IndentData {
        private String indent = "";

        public String getIndent() {
            return indent;
        }

        public void setIndent(String indent) {
            this.indent = indent;
        }
    }
    
    private class PrintingState extends BaseState {
        
        public PrintingState() {}

        public PrintingState(String elementName) {
            super(elementName);
        }

        @Override
        public BaseState startElement(Attributes attributes) {
            IndentData indentData = (IndentData) getData();
            String indent = indentData.getIndent() + "  ";
            indentData.setIndent(indent);
            System.out.println(indent + getElementName());
            for(int i = 0; i < attributes.getLength(); i++) {
                System.out.println(indent + "    " + attributes.getQName(i) + " : " + attributes.getValue(i));
            }
            return super.startElement(attributes); 
        }
        
        @Override
        public BaseState endElement() {
            IndentData indentData = (IndentData)getData();
            String indent = indentData.getIndent();
            indentData.setIndent(indent.substring(0, indent.length()-2));
            return this;
        }
    }
```
A state tree example is like

```java
        BaseState state = new BaseState()
                .child(new PrintingState("Persons")
                            .child(new PrintingState("Person")
                                    .child(new PrintingState("Name")
                                        .child(new PrintingState("FirstName")
                                        .child(new PrintingState("LastName"))                                         
                                    )
                            )
                            .setData(new IndentData()) // must be after setting children to propagate the data object to them.
                );

```

for the XML 
```xml
<Persons>
	<Person department="Development">
		<Name>
			<FirstName>Bob</FirstName>
			<LastName>Robbinson</LastName>
		</Name>
	</Person>
	<Person department="HR">
		<Name>
			<FirstName>Yonia</FirstName>
			<LastName>Pupkin</LastName>
		</Name>
	</Person>
</Persons>
```