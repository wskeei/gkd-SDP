import FieldGuide from "../../../start-guide";
import { guideCopy } from "../../../start-copy";
import { guideMetadata } from "../../../start-metadata";

const copy = guideCopy["en"];
export const metadata = guideMetadata(copy);
export default function Page() { return <FieldGuide copy={copy} />; }
