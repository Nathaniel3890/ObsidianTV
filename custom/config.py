from pathlib import Path
import re
VERSION=Path('VERSION').read_text(encoding='ascii').strip()
if not re.fullmatch(r'(?:0|[1-9][0-9]*)\.(?:0|[1-9][0-9]*)\.(?:0|[1-9][0-9]*)',VERSION):
    raise ValueError('Expected major.minor.patch')
REPO='Nathaniel3890/ObsidianTV'
PROJECT='https://github.com/'+REPO
ADD='https://morphe.software/add-source?github='+REPO+'&name=ObsidianTV&app=tv.twitch.android.app'
FILE='ObsidianTV-'+VERSION+'.mpp'
