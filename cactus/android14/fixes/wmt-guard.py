from pathlib import Path
import sys

source=Path(sys.argv[1])
text=source.read_text()
if "cactus: optional INFRA" in text:
    sys.exit(0)
prefix="static VOID consys_set_pdma_axi_rready_force_high(UINT32 enable)\n{\n"
assert text.count(prefix)==1
text=text.replace(prefix,prefix+"\tif (!conn_reg.mcu_conn_hif_pdma_base)\n\t\treturn;\n")
prefix="static VOID consys_infra_reg_dump(VOID)\n{\n"
before,body=text.split(prefix)
reads,rest=body.split("WMT_PLAT_PR_INFO",1)
assert reads.count("UINT32 ")==4
text=before+prefix+"""	UINT32 infra_topaxi_si3_sta, infra_topaxi_mi_sta;
	UINT32 infra_topaxi_prot_sta0, infra_topaxi_prot_sta1;

	/* cactus: optional INFRA diagnostics are not mapped by older DTs. */
	if (!conn_reg.infracfg_reg_base || !conn_reg.topckgen_base)
		return;
"""+reads.replace("UINT32 ","")+"WMT_PLAT_PR_INFO"+rest
source.write_text(text)
